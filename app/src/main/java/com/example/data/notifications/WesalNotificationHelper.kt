package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.NotificationTonePreset

object WesalNotificationHelper {
    const val CHANNEL_MESSAGES = "wesal_messages"
    const val CHANNEL_CALLS = "wesal_calls"
    const val CHANNEL_VOICE_PLAYBACK = "wesal_voice_playback"
    const val VOICE_PLAYBACK_NOTIFICATION_ID = 4091
    const val ACTION_VOICE_TOGGLE = "com.example.action.VOICE_TOGGLE"
    const val ACTION_VOICE_STOP = "com.example.action.VOICE_STOP"

    const val EXTRA_CHAT_ID = "extra_chat_id"
    const val EXTRA_MESSAGE_ID = "extra_message_id"
    const val EXTRA_CALL_ID = "extra_call_id"

    @Volatile
    var activeChatId: String? = null

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "الرسائل والتحديثات",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "تنبيهات الرسائل الواردة وردود المجموعات"
            enableVibration(true)
        }

        val callsChannel = NotificationChannel(
            CHANNEL_CALLS,
            "المكالمات الواردة",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "تنبيهات المكالمات الصوتية والمرئية"
            enableVibration(true)
        }

        val voiceChannel = NotificationChannel(
            CHANNEL_VOICE_PLAYBACK,
            "تشغيل الرسائل الصوتية",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "عناصر التحكم في تشغيل الرسائل الصوتية بالخلفية"
            setSound(null, null)
            enableVibration(false)
        }

        manager.createNotificationChannels(listOf(messagesChannel, callsChannel, voiceChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showMessageNotification(
        context: Context,
        title: String,
        body: String,
        chatId: String,
        messageId: String = "",
        tonePreset: NotificationTonePreset = NotificationTonePreset.SYSTEM_DEFAULT,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CHAT_ID, chatId)
            putExtra(EXTRA_MESSAGE_ID, messageId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            chatId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification_wesal)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (tonePreset == NotificationTonePreset.SILENT) {
            builder.setSilent(true)
        }

        val notification = builder.build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                NotificationManagerCompat.from(context).notify(chatId.hashCode(), notification)
            } catch (_: SecurityException) {
                // Ignored if notification permission was revoked between check and notify
            }
        }
    }

    fun showIncomingCallNotification(
        context: Context,
        callerName: String,
        isVideo: Boolean,
        callId: String,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ID, callId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            callId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val subtitle = if (isVideo) "مكالمة فيديو واردة عبر وصال" else "مكالمة صوتية واردة عبر وصال"
        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_notification_wesal)
            .setContentTitle(callerName.ifBlank { "مستخدم وصال" })
            .setContentText(subtitle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                NotificationManagerCompat.from(context).notify(callId.hashCode(), notification)
            } catch (_: SecurityException) {
                // Ignored if notification permission was revoked between check and notify
            }
        }
    }

    fun showVoicePlaybackNotification(
        context: Context,
        title: String,
        isPlaying: Boolean,
        speedLabel: String,
        chatId: String?,
        messageId: String?,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!chatId.isNullOrBlank()) putExtra(EXTRA_CHAT_ID, chatId)
            if (!messageId.isNullOrBlank()) putExtra(EXTRA_MESSAGE_ID, messageId)
        }
        val openPending = PendingIntent.getActivity(
            context,
            VOICE_PLAYBACK_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleIntent = Intent(ACTION_VOICE_TOGGLE).setPackage(context.packageName)
        val togglePending = PendingIntent.getBroadcast(
            context,
            VOICE_PLAYBACK_NOTIFICATION_ID + 1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(ACTION_VOICE_STOP).setPackage(context.packageName)
        val stopPending = PendingIntent.getBroadcast(
            context,
            VOICE_PLAYBACK_NOTIFICATION_ID + 2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val statusText = buildString {
            append(if (isPlaying) "قيد التشغيل" else "متوقف مؤقتاً")
            append(" • السرعة ")
            append(speedLabel)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_VOICE_PLAYBACK)
            .setSmallIcon(R.drawable.ic_notification_wesal)
            .setContentTitle(title.ifBlank { "رسالة صوتية" })
            .setContentText(statusText)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "إيقاف مؤقت" else "متابعة",
                togglePending,
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "إغلاق",
                stopPending,
            )
            .build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                NotificationManagerCompat.from(context).notify(VOICE_PLAYBACK_NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
                // Ignored if notification permission was revoked between check and notify
            }
        }
    }

    fun cancelCallNotification(context: Context, callId: String) {
        if (callId.isBlank()) return
        runCatching {
            NotificationManagerCompat.from(context).cancel(callId.hashCode())
        }
    }

    fun dismissVoicePlaybackNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(VOICE_PLAYBACK_NOTIFICATION_ID)
        }
    }

    fun cancelAllNotifications(context: Context) {
        activeChatId = null
        runCatching {
            NotificationManagerCompat.from(context).cancelAll()
        }
    }
}
