package com.example.notifications

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.LuminaRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Firebase Cloud Messaging (FCM) service for Lumina:
 * - Persists refreshed device FCM tokens to Firestore `/fcm_tokens/{accountUserId}` whenever signed in.
 * - Handles incoming push notifications for NEW_MESSAGE, NEW_FOLLOWER, and COLLABORATION_REQUEST events.
 */
class LuminaFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("LuminaFCM", "Received refreshed FCM token (length=${token.length})")
        LuminaNotificationHelper.saveCachedFcmToken(applicationContext, token)

        val currentAuthUser = Firebase.auth.currentUser ?: return
        val prefs = applicationContext.getSharedPreferences(
            LuminaNotificationHelper.NOTIF_PREFS_NAME,
            Context.MODE_PRIVATE
        )
        val accountUserId = prefs.getString(
            LuminaNotificationHelper.KEY_ACTIVE_ACCOUNT_ID,
            currentAuthUser.uid
        ).orEmpty().ifBlank { currentAuthUser.uid }

        serviceScope.launch {
            try {
                val databaseId = applicationContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = LuminaRepository(db)
                repo.saveFcmDeviceToken(accountUserId = accountUserId, fcmToken = token)
            } catch (e: Exception) {
                Log.w("LuminaFCM", "Failed to sync refreshed FCM token to Firestore", e)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val type = data["type"].orEmpty().ifBlank { LuminaNotificationHelper.TYPE_NEW_MESSAGE }
        val title = data["title"]
            ?: remoteMessage.notification?.title
            ?: when (type) {
                LuminaNotificationHelper.TYPE_POST_LIKE -> "New Like"
                LuminaNotificationHelper.TYPE_NEW_FOLLOWER -> "New Follower"
                LuminaNotificationHelper.TYPE_COLLABORATION_REQUEST -> "Collaboration Request"
                else -> "New Message"
            }
        val body = data["body"]
            ?: remoteMessage.notification?.body
            ?: "You have a new update on Lumina."
        val targetId = data["targetId"].orEmpty()
        val notifKey = data["notificationId"] ?: remoteMessage.messageId.orEmpty()

        LuminaNotificationHelper.showPushNotification(
            context = applicationContext,
            type = type,
            title = title,
            body = body,
            targetId = targetId,
            notificationKey = notifKey
        )
    }
}
