package com.example

import com.example.data.model.CallRecord
import com.example.data.model.CustomFolder
import com.example.data.model.GroupActivity
import com.example.data.model.GroupActivityType
import com.example.data.model.InChatSearchFilter
import com.example.data.model.MessageType
import com.example.data.model.NotificationTonePreset
import com.example.data.model.OutboxMessage
import com.example.data.model.OutboxStatus
import com.example.data.model.ProfileThemePreset
import com.example.data.model.RsvpResponse
import com.example.data.model.ScheduleTimeValidator
import com.example.data.model.ScheduleValidationResult
import com.example.data.model.StatusItem
import com.example.data.model.StoryPrivacy
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import com.example.data.webrtc.CallNetworkStats
import com.example.data.webrtc.NetworkQuality
import com.example.data.webrtc.WebRtcConnectionState
import com.example.data.work.OutboxRetryClassifier
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WesalDomainModelsTest {

    @Test
    fun `callRecord pairKey is symmetric and trims whitespace`() {
        assertEquals("alice_bob", CallRecord.pairKey("bob", "alice"))
        assertEquals("alice_bob", CallRecord.pairKey("  alice ", "bob  "))
        assertEquals("u1_u2", CallRecord.pairKey("u2", "u1"))
    }

    @Test
    fun `statusItem isVisibleTo enforces privacy modes, archive state, and author override`() {
        val base = StatusItem(
            id = "s1",
            authorId = "author1",
            active = true,
            archived = false,
        )

        // Author always sees own story even if archived/inactive
        assertTrue(base.copy(active = false, archived = true).isVisibleTo("author1", emptySet()))
        assertFalse(base.copy(active = false).isVisibleTo("viewer1", setOf("author1")))
        assertFalse(base.copy(archived = true).isVisibleTo("viewer1", setOf("author1")))

        // EVERYONE
        assertTrue(base.copy(privacyMode = StoryPrivacy.EVERYONE.name).isVisibleTo("stranger", emptySet()))

        // CONTACTS
        val contactsOnly = base.copy(privacyMode = StoryPrivacy.CONTACTS.name)
        assertTrue(contactsOnly.isVisibleTo("friend1", setOf("author1")))
        assertFalse(contactsOnly.isVisibleTo("stranger", emptySet()))

        // EXCLUDE
        val excluded = base.copy(
            privacyMode = StoryPrivacy.EXCLUDE.name,
            excludedViewerIds = listOf("blocked_viewer"),
        )
        assertFalse(excluded.isVisibleTo("blocked_viewer", setOf("author1")))
        assertTrue(excluded.isVisibleTo("other_viewer", emptySet()))

        // CUSTOM
        val custom = base.copy(
            privacyMode = StoryPrivacy.CUSTOM.name,
            allowedViewerIds = listOf("vip1", "vip2"),
        )
        assertTrue(custom.isVisibleTo("vip2", emptySet()))
        assertFalse(custom.isVisibleTo("regular", setOf("author1")))
    }

    @Test
    fun `customFolder encode and decode roundtrips cleanly and rejects invalid raw values`() {
        val folder = CustomFolder(
            id = "f_work",
            name = "العمل والمشاريع",
            iconKey = "WORK",
            chatIds = listOf("c1", "c2", "c3"),
        )
        val encoded = folder.encode()
        val decoded = CustomFolder.decode(encoded)
        assertEquals(folder, decoded)

        assertNull(CustomFolder.decode("malformed_without_separator"))
        assertNull(CustomFolder.decode("||name_without_id"))
        assertNull(CustomFolder.decode("id_without_name||   "))
    }

    @Test
    fun `profile themes, group activities, and search filter metadata behave deterministically`() {
        assertEquals(ProfileThemePreset.EMERALD_GOLD, ProfileThemePreset.fromRaw("EMERALD_GOLD"))
        assertEquals(ProfileThemePreset.DEFAULT, ProfileThemePreset.fromRaw("NON_EXISTENT"))

        assertEquals(GroupActivityType.TASK, GroupActivityType.fromRaw("TASK"))
        assertEquals(GroupActivityType.EVENT, GroupActivityType.fromRaw(null))

        val activity = GroupActivity(
            id = "act1",
            type = GroupActivityType.EVENT.name,
            rsvps = mapOf(
                "u1" to RsvpResponse.GOING.name,
                "u2" to RsvpResponse.GOING.name,
                "u3" to RsvpResponse.MAYBE.name,
                "u4" to RsvpResponse.DECLINED.name,
            ),
        )
        assertEquals(2, activity.goingCount())
        assertEquals(1, activity.maybeCount())
        assertEquals(RsvpResponse.GOING, activity.rsvpFor("u1"))
        assertNull(activity.rsvpFor("u99"))

        assertFalse(InChatSearchFilter().isActive)
        assertTrue(InChatSearchFilter(query = "مرحبا").isActive)
        assertTrue(InChatSearchFilter(mediaType = MessageType.AUDIO).isActive)
        assertTrue(InChatSearchFilter(importantOnly = true).isActive)
        assertTrue(InChatSearchFilter(daysWindow = 7).isActive)
    }

    @Test
    fun `network quality and webrtc connection states preserve expected bar counts`() {
        assertEquals(3, NetworkQuality.EXCELLENT.bars)
        assertEquals(2, NetworkQuality.FAIR.bars)
        assertEquals(1, NetworkQuality.POOR.bars)
        assertEquals(0, NetworkQuality.UNKNOWN.bars)

        val defaultStats = CallNetworkStats()
        assertEquals(NetworkQuality.UNKNOWN, defaultStats.quality)
        assertNull(defaultStats.rttMs)
        assertEquals("متصل", WebRtcConnectionState.CONNECTED.labelAr)
    }

    @Test
    fun `username policy supports 3-char handles, normalizes case, and detects username queries`() {
        assertEquals(3, UsernamePolicy.MIN_LENGTH)

        val validThree = UsernamePolicy.validate("@Ali")
        assertTrue(validThree is UsernameValidationResult.Valid)
        val validParsed = validThree as UsernameValidationResult.Valid
        assertEquals("Ali", validParsed.username)
        assertEquals("ali", validParsed.normalizedUsername)

        assertTrue(UsernamePolicy.validate("ab") is UsernameValidationResult.Invalid)
        assertTrue(UsernamePolicy.validate("123") is UsernameValidationResult.Invalid)

        assertTrue(UsernamePolicy.looksLikeUsernameQuery("@ali"))
        assertTrue(UsernamePolicy.looksLikeUsernameQuery("ali"))
        assertFalse(UsernamePolicy.looksLikeUsernameQuery("ab"))
        assertFalse(UsernamePolicy.looksLikeUsernameQuery("مرحبا"))
    }

    @Test
    fun `outboxMessage backoff schedule, retry readiness, and error classifier behave deterministically`() {
        assertEquals(10_000L, OutboxMessage.computeBackoffDelayMillis(0))
        assertEquals(20_000L, OutboxMessage.computeBackoffDelayMillis(1))
        assertEquals(40_000L, OutboxMessage.computeBackoffDelayMillis(2))
        assertEquals(900_000L, OutboxMessage.computeBackoffDelayMillis(10))

        val now = 1_000_000L
        val queuedReady = OutboxMessage(
            id = "out_1",
            chatId = "c1",
            type = MessageType.TEXT.name,
            text = "مرحباً",
            status = OutboxStatus.QUEUED.name,
            retryCount = 1L,
            maxRetries = 6L,
            nextRetryAtMillis = now - 100L,
        )
        assertTrue(queuedReady.hasRemainingRetries())
        assertTrue(queuedReady.isReadyForAttempt(now))
        assertEquals("مرحباً", queuedReady.previewText())

        val futureBackoff = queuedReady.copy(nextRetryAtMillis = now + 30_000L)
        assertFalse(futureBackoff.isReadyForAttempt(now))

        val failedPermanent = queuedReady.copy(status = OutboxStatus.FAILED.name)
        assertFalse(failedPermanent.isReadyForAttempt(now))

        val exhausted = queuedReady.copy(retryCount = 6L, maxRetries = 6L)
        assertFalse(exhausted.hasRemainingRetries())
        assertFalse(exhausted.isReadyForAttempt(now))

        // Transient vs permanent failure classification (Firestore SDK cases verified under Robolectric)
        assertTrue(OutboxRetryClassifier.isRetryableFailure(IOException("timeout")))
        assertFalse(OutboxRetryClassifier.isRetryableFailure(IllegalArgumentException("bad payload")))
        assertFalse(OutboxRetryClassifier.isRetryableFailure(IllegalStateException("admin only")))
    }

    @Test
    fun `notificationTonePreset and scheduleTimeValidator behave deterministically`() {
        assertEquals(NotificationTonePreset.CRYSTAL_CHIME, NotificationTonePreset.fromRaw("CRYSTAL_CHIME"))
        assertEquals(NotificationTonePreset.SILENT, NotificationTonePreset.fromRaw("SILENT"))
        assertEquals(NotificationTonePreset.SYSTEM_DEFAULT, NotificationTonePreset.fromRaw("UNKNOWN_TONE"))
        assertEquals(NotificationTonePreset.SYSTEM_DEFAULT, NotificationTonePreset.fromRaw(null))

        val now = 1_700_000_000_000L
        assertTrue(ScheduleTimeValidator.validateFutureTime(now + 120_000L, nowMillis = now) is ScheduleValidationResult.Valid)
        assertTrue(ScheduleTimeValidator.validateFutureTime(now - 5_000L, nowMillis = now) is ScheduleValidationResult.Invalid)
        assertTrue(ScheduleTimeValidator.validateFutureTime(now + 10_000L, nowMillis = now) is ScheduleValidationResult.Invalid)
    }
}
