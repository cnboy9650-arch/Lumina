package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object LuminaNotificationHelper {
    const val CHANNEL_MESSAGES = "lumina_messages"
    const val CHANNEL_FOLLOWERS = "lumina_followers"
    const val CHANNEL_COLLABORATIONS = "lumina_collaborations"
    const val CHANNEL_LIKES = "lumina_likes"

    const val EXTRA_NOTIF_TYPE = "lumina_notif_type"
    const val EXTRA_NOTIF_TARGET_ID = "lumina_notif_target_id"

    const val TYPE_NEW_MESSAGE = "NEW_MESSAGE"
    const val TYPE_NEW_FOLLOWER = "NEW_FOLLOWER"
    const val TYPE_COLLABORATION_REQUEST = "COLLABORATION_REQUEST"
    const val TYPE_POST_LIKE = "POST_LIKE"

    const val NOTIF_PREFS_NAME = "lumina_notification_prefs"
    const val KEY_NOTIFY_PUSH = "notify_push"
    const val KEY_NOTIFY_MESSAGES = "notify_messages"
    const val KEY_NOTIFY_FOLLOWERS = "notify_followers"
    const val KEY_NOTIFY_LIKES = "notify_likes"
    const val KEY_ACTIVE_ACCOUNT_ID = "active_account_id"
    const val KEY_LAST_FCM_TOKEN = "last_fcm_token"

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Direct Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Real-time notifications for new 1-on-1 direct messages."
            enableVibration(true)
        }

        val followersChannel = NotificationChannel(
            CHANNEL_FOLLOWERS,
            "New Followers",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications when someone starts following your account."
        }

        val collaborationsChannel = NotificationChannel(
            CHANNEL_COLLABORATIONS,
            "Collaboration Requests",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifications when someone invites you to collaborate or mentions you on a post."
            enableVibration(true)
        }

        val likesChannel = NotificationChannel(
            CHANNEL_LIKES,
            "Post Likes",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications when someone likes one of your posts."
        }

        manager.createNotificationChannels(
            listOf(messagesChannel, followersChannel, collaborationsChannel, likesChannel)
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun cacheNotificationPreferences(
        context: Context,
        accountUserId: String,
        notifyPush: Boolean,
        notifyMessages: Boolean,
        notifyFollowers: Boolean,
        notifyLikes: Boolean = true
    ) {
        context.getSharedPreferences(NOTIF_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_ACCOUNT_ID, accountUserId)
            .putBoolean(KEY_NOTIFY_PUSH, notifyPush)
            .putBoolean(KEY_NOTIFY_MESSAGES, notifyMessages)
            .putBoolean(KEY_NOTIFY_FOLLOWERS, notifyFollowers)
            .putBoolean(KEY_NOTIFY_LIKES, notifyLikes)
            .apply()
    }

    fun saveCachedFcmToken(context: Context, token: String) {
        context.getSharedPreferences(NOTIF_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_FCM_TOKEN, token)
            .apply()
    }

    fun getCachedFcmToken(context: Context): String {
        return context.getSharedPreferences(NOTIF_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_FCM_TOKEN, "")
            .orEmpty()
    }

    fun isNotificationTypeAllowed(context: Context, type: String): Boolean {
        val prefs = context.getSharedPreferences(NOTIF_PREFS_NAME, Context.MODE_PRIVATE)
        val masterPush = prefs.getBoolean(KEY_NOTIFY_PUSH, true)
        if (!masterPush) return false
        return when (type) {
            TYPE_NEW_MESSAGE -> prefs.getBoolean(KEY_NOTIFY_MESSAGES, true)
            TYPE_NEW_FOLLOWER -> prefs.getBoolean(KEY_NOTIFY_FOLLOWERS, true)
            TYPE_POST_LIKE -> prefs.getBoolean(KEY_NOTIFY_LIKES, true)
            TYPE_COLLABORATION_REQUEST -> true
            else -> true
        }
    }

    fun showPushNotification(
        context: Context,
        type: String,
        title: String,
        body: String,
        targetId: String = "",
        notificationKey: String = ""
    ) {
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) {
            Log.d("LuminaNotif", "Skipping notification display: POST_NOTIFICATIONS not granted.")
            return
        }
        if (!isNotificationTypeAllowed(context, type)) {
            Log.d("LuminaNotif", "Skipping notification display: disabled by user preferences ($type).")
            return
        }

        val channelId = when (type) {
            TYPE_NEW_MESSAGE -> CHANNEL_MESSAGES
            TYPE_NEW_FOLLOWER -> CHANNEL_FOLLOWERS
            TYPE_COLLABORATION_REQUEST -> CHANNEL_COLLABORATIONS
            TYPE_POST_LIKE -> CHANNEL_LIKES
            else -> CHANNEL_MESSAGES
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIF_TYPE, type)
            putExtra(EXTRA_NOTIF_TARGET_ID, targetId)
        }

        val notifId = if (notificationKey.isNotBlank()) {
            notificationKey.hashCode()
        } else {
            (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = if (type == TYPE_NEW_FOLLOWER || type == TYPE_POST_LIKE) {
            NotificationCompat.PRIORITY_DEFAULT
        } else {
            NotificationCompat.PRIORITY_HIGH
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title.ifBlank { context.getString(R.string.app_name) })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (e: SecurityException) {
            Log.w("LuminaNotif", "SecurityException showing notification", e)
        }
    }
}
