package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CallStatus
import com.example.data.model.ContactRequest
import com.example.data.model.ContactRequestStatus
import com.example.data.model.DirectoryUser
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.example.data.model.OutboxMessage
import com.example.data.model.OutboxStatus
import com.example.data.model.UsernameLookupState
import com.example.data.notifications.CallNotificationActionReceiver
import com.example.data.notifications.WesalNotificationHelper
import com.example.ui.screens.UsernameLookupResultPanel
import com.example.ui.theme.WesalTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MessagingRealtimeAndCallsRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `outboxMessage maps to renderable optimistic message with local media preview and deterministic id`() {
        val outbox = OutboxMessage(
            id = "msg_client_101",
            chatId = "chat_1",
            type = MessageType.IMAGE.name,
            text = "صورة جديدة",
            localFilePath = "/tmp/staged_photo.jpg",
            status = OutboxStatus.SENDING.name,
        )

        val pending = outbox.toPendingChatMessage(
            senderId = "uid_sender",
            senderName = "علي",
            participantIds = listOf("uid_sender", "uid_peer"),
        )
        assertEquals("msg_client_101", pending.id)
        assertEquals("msg_client_101", pending.effectiveMessageId())
        assertTrue(pending.pendingSync)
        assertEquals("SENDING", pending.deliveryStatus)
        assertEquals("/tmp/staged_photo.jpg", pending.localFilePath)
        assertTrue(pending.hasRenderableMedia())
        assertNull(pending.sendFailedError)

        val failedPending = outbox.copy(
            status = OutboxStatus.FAILED.name,
            lastError = "تعذر الرفع",
        ).toPendingChatMessage(
            senderId = "uid_sender",
            senderName = "علي",
        )
        assertEquals("FAILED", failedPending.deliveryStatus)
        assertEquals("تعذر الرفع", failedPending.sendFailedError)
    }

    @Test
    fun `message hasRenderableMedia detects local video thumbnail and local file path before remote upload completes`() {
        val localPhoto = Message(
            id = "m_local_1",
            type = MessageType.IMAGE.name,
            localFilePath = "/cache/img.webp",
        )
        assertTrue(localPhoto.hasRenderableMedia())

        val localVideo = Message(
            id = "m_local_2",
            type = MessageType.VIDEO.name,
            localThumbnailPath = "/cache/thumb.jpg",
        )
        assertTrue(localVideo.hasRenderableMedia())

        val plainText = Message(
            id = "m_text_1",
            type = MessageType.TEXT.name,
            text = "مرحبا",
        )
        assertFalse(plainText.hasRenderableMedia())
    }

    @Test
    fun `callStatus finite state machine enforces valid transitions and terminal immutability`() {
        assertTrue(CallStatus.INITIATING.canTransitionTo(CallStatus.RINGING))
        assertTrue(CallStatus.INITIATING.canTransitionTo(CallStatus.CANCELLED))
        assertTrue(CallStatus.RINGING.canTransitionTo(CallStatus.ACCEPTED))
        assertTrue(CallStatus.RINGING.canTransitionTo(CallStatus.CONNECTING))
        assertTrue(CallStatus.RINGING.canTransitionTo(CallStatus.REJECTED))
        assertTrue(CallStatus.RINGING.canTransitionTo(CallStatus.MISSED))
        assertTrue(CallStatus.RINGING.canTransitionTo(CallStatus.CANCELLED))
        assertTrue(CallStatus.ACCEPTED.canTransitionTo(CallStatus.CONNECTING))
        assertTrue(CallStatus.CONNECTING.canTransitionTo(CallStatus.ACTIVE))
        assertTrue(CallStatus.CONNECTING.canTransitionTo(CallStatus.FAILED))
        assertTrue(CallStatus.ACTIVE.canTransitionTo(CallStatus.ENDED))

        val terminalStates = listOf(
            CallStatus.REJECTED,
            CallStatus.DECLINED,
            CallStatus.MISSED,
            CallStatus.CANCELLED,
            CallStatus.ENDED,
            CallStatus.FAILED,
        )
        terminalStates.forEach { terminal ->
            assertTrue("${terminal.name} must be terminal", terminal.isTerminal())
            CallStatus.entries.forEach { target ->
                assertFalse(
                    "Terminal state ${terminal.name} must not transition to ${target.name}",
                    terminal.canTransitionTo(target),
                )
            }
        }
    }

    @Test
    fun `incoming call notification posts CallStyle actions and clears cleanly with activeChatId on signout`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)

        WesalNotificationHelper.activeChatId = "chat_abc"
        WesalNotificationHelper.showIncomingCallNotification(
            context = app,
            callId = "call_vid_42",
            callerName = "سارة",
            isVideo = true,
        )

        val notifId = WesalNotificationHelper.callNotificationId("call_vid_42")
        assertNotEquals(0, notifId)
        val posted = shadowNm.getNotification(notifId)
        assertTrue(posted != null)
        assertEquals(Notification.CATEGORY_CALL, posted?.category)
        assertTrue(
            posted?.extras?.containsKey(Notification.EXTRA_ANSWER_INTENT) == true ||
                (posted?.actions?.size ?: 0) >= 2
        )

        val acceptActionIntent = Intent(app, CallNotificationActionReceiver::class.java).apply {
            action = WesalNotificationHelper.ACTION_ACCEPT_CALL
            putExtra(WesalNotificationHelper.EXTRA_CALL_ID, "call_vid_42")
        }
        assertEquals(WesalNotificationHelper.ACTION_ACCEPT_CALL, acceptActionIntent.action)

        WesalNotificationHelper.cancelAllNotifications(app)
        assertNull(WesalNotificationHelper.activeChatId)
        assertEquals(0, shadowNm.allNotifications.size)
    }

    @Test
    fun `usernameLookupResultPanel renders relationship badges for saved, outgoing, incoming, and blocked peers`() {
        val peer = DirectoryUser(
            uid = "uid_peer_9",
            displayName = "نور",
            username = "noor_99",
            normalizedUsername = "noor_99",
            about = "متاح",
        )

        var savedIds by mutableStateOf(setOf("uid_peer_9"))
        var outgoingMap by mutableStateOf(emptyMap<String, ContactRequest>())
        var incomingMap by mutableStateOf(emptyMap<String, ContactRequest>())
        var blockedIds by mutableStateOf(emptySet<String>())

        composeRule.setContent {
            WesalTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    UsernameLookupResultPanel(
                        state = UsernameLookupState.Found(user = peer, normalizedQuery = "noor_99"),
                        currentUserId = "uid_me",
                        savedIds = savedIds,
                        incomingByUid = incomingMap,
                        outgoingByUid = outgoingMap,
                        blockedIds = blockedIds,
                        onOpenProfile = {},
                        onStartChat = {},
                        onToggleSave = {},
                        onRetry = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("في جهاتك").assertIsDisplayed()

        savedIds = emptySet()
        outgoingMap = mapOf(
            "uid_peer_9" to ContactRequest(
                id = "req_1",
                fromUid = "uid_me",
                toUid = "uid_peer_9",
                status = ContactRequestStatus.PENDING.name,
            )
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تم إرسال الطلب").assertIsDisplayed()

        outgoingMap = emptyMap()
        incomingMap = mapOf(
            "uid_peer_9" to ContactRequest(
                id = "req_2",
                fromUid = "uid_peer_9",
                toUid = "uid_me",
                status = ContactRequestStatus.PENDING.name,
            )
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("طلب وارد").assertIsDisplayed()

        incomingMap = emptyMap()
        blockedIds = setOf("uid_peer_9")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("محظور").assertIsDisplayed()
        composeRule.onNodeWithTag("username_lookup_message_button").assertIsNotEnabled()
    }
}
