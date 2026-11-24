package com.example.data.notifications

import android.util.Log
import com.example.data.firestore.FirestoreProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class WesalMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = Firebase.auth.currentUser?.uid ?: return
        runCatching {
            FirestoreProvider.getInstance(applicationContext)
                .collection("users")
                .document(uid)
                .update(
                    mapOf(
                        "fcmToken" to token,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
        }.onFailure { err ->
            Log.w(TAG, "Failed to update refreshed FCM token: ${err.message}")
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = data["type"].orEmpty()
        val chatId = data["chatId"].orEmpty()
        val callId = data["callId"].orEmpty()
        val messageId = data["messageId"].orEmpty()

        val title = data["title"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.title
            ?: "وصال"
        val body = data["body"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.body
            ?: ""

        if (type.equals("CALL", ignoreCase = true) || callId.isNotBlank()) {
            val isVideo = data["callType"].equals("VIDEO", ignoreCase = true)
            WesalNotificationHelper.showIncomingCallNotification(
                context = applicationContext,
                callerName = title,
                isVideo = isVideo,
                callId = callId.ifBlank { "call_${System.currentTimeMillis()}" },
            )
            return
        }

        if (chatId.isNotBlank() && WesalNotificationHelper.activeChatId == chatId) {
            return
        }

        if (body.isNotBlank() || title.isNotBlank()) {
            WesalNotificationHelper.showMessageNotification(
                context = applicationContext,
                title = title,
                body = body.ifBlank { "رسالة جديدة عبر وصال" },
                chatId = chatId,
                messageId = messageId,
            )
        }
    }

    private companion object {
        private const val TAG = "WesalMessagingService"
    }
}
