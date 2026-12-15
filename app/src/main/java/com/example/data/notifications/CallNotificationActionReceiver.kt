package com.example.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.data.firestore.FirestoreProvider
import com.example.data.repository.CallRepository
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CallNotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val callId = intent.getStringExtra(WesalNotificationHelper.EXTRA_CALL_ID).orEmpty()
        if (callId.isBlank()) return
        val appContext = context.applicationContext

        when (intent.action) {
            WesalNotificationHelper.ACTION_ACCEPT_CALL -> {
                WesalNotificationHelper.cancelCallNotification(appContext, callId)
                val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(WesalNotificationHelper.EXTRA_CALL_ID, callId)
                    putExtra(WesalNotificationHelper.EXTRA_AUTO_ACCEPT, true)
                }
                appContext.startActivity(launchIntent)
            }

            WesalNotificationHelper.ACTION_DECLINE_CALL -> {
                WesalNotificationHelper.cancelCallNotification(appContext, callId)
                if (FirebaseApp.getApps(appContext).isEmpty()) return
                if (Firebase.auth.currentUser == null) return
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val db = FirestoreProvider.getReadyInstance(appContext)
                        com.example.data.WesalAppContainer.getOrCreate(db, Firebase.auth)
                            .callRepository
                            .rejectCall(callId)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
