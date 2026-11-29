package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authUid: String = "",
    val email: String = "",
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarBase64: String = "",
    val passwordHash: String = "",
    val onboardingStep: Int = 1,
    val privateAccount: Boolean = false,
    val messagePrivacy: String = "Everyone",
    val activityStatusVisible: Boolean = true,
    val profileVisibility: String = "Public",
    val notifyMessages: Boolean = true,
    val notifyFollowers: Boolean = true,
    val notifyLikes: Boolean = true,
    val notifyComments: Boolean = true,
    val notifyPush: Boolean = true,
    val notifyEmail: Boolean = false,
    val themeMode: String = "SYSTEM",
    val language: String = "English",
    val mediaQuality: String = "HIGH",
    val dataSaver: Boolean = false,
    val autoplayPref: String = "WIFI_ONLY",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsernameClaim(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authUid: String = "",
    val username: String = "",
    val email: String = "",
    val displayName: String = "",
    val avatarBase64: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authUid: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarBase64: String = "",
    val imageUrl: String = "",
    val imageStoragePath: String = "",
    val imageBase64: String = "",
    val caption: String = "",
    val hashtags: String = "",
    val locationTag: String = "",
    val taggedUsernames: String = "",
    val aspectRatioLabel: String = "1:1",
    val commentsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val displayImageSource: String
        get() = imageUrl.ifBlank { imageBase64 }
}

@Keep
@IgnoreExtraProperties
data class PostLike(
    @DocumentId val id: String = "",
    val postId: String = "",
    val userId: String = "",
    val authUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val userId: String = "",
    val authUid: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarBase64: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRelation(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val followingId: String = "",
    val authUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowingEntry(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val followingId: String = "",
    val authUid: String = "",
    val targetUsername: String = "",
    val targetDisplayName: String = "",
    val targetAvatarBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userAId: String = "",
    val userAUsername: String = "",
    val userADisplayName: String = "",
    val userAAvatarBase64: String = "",
    val userATyping: Boolean = false,
    val userAUnreadCount: Int = 0,
    val userBId: String = "",
    val userBUsername: String = "",
    val userBDisplayName: String = "",
    val userBAvatarBase64: String = "",
    val userBTyping: Boolean = false,
    val userBUnreadCount: Int = 0,
    val lastMessageText: String = "",
    val lastSenderId: String = "",
    val lastMessageRead: Boolean = false,
    val authUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun peerIdFor(currentUserId: String): String =
        if (userAId == currentUserId) userBId else userAId

    fun peerUsernameFor(currentUserId: String): String =
        if (userAId == currentUserId) userBUsername else userAUsername

    fun peerDisplayNameFor(currentUserId: String): String =
        if (userAId == currentUserId) userBDisplayName else userADisplayName

    fun peerAvatarFor(currentUserId: String): String =
        if (userAId == currentUserId) userBAvatarBase64 else userAAvatarBase64

    fun peerTypingFor(currentUserId: String): Boolean =
        if (userAId == currentUserId) userBTyping else userATyping

    fun myTypingFor(currentUserId: String): Boolean =
        if (userAId == currentUserId) userATyping else userBTyping

    fun typingFieldFor(currentUserId: String): String =
        if (userAId == currentUserId) "userATyping" else "userBTyping"

    fun unreadCountFor(currentUserId: String): Int =
        if (userAId == currentUserId) userAUnreadCount else userBUnreadCount

    fun myUnreadFieldFor(currentUserId: String): String =
        if (userAId == currentUserId) "userAUnreadCount" else "userBUnreadCount"

    fun peerUnreadFieldFor(currentUserId: String): String =
        if (userAId == currentUserId) "userBUnreadCount" else "userAUnreadCount"
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val authUid: String = "",
    val text: String = "",
    val imageBase64: String = "",
    val readByRecipient: Boolean = false,
    val readAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPost(
    @DocumentId val id: String = "",
    val postId: String = "",
    val userId: String = "",
    val authUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostReport(
    @DocumentId val id: String = "",
    val postId: String = "",
    val postAuthorId: String = "",
    val postAuthorUsername: String = "",
    val reporterUserId: String = "",
    val reporterUsername: String = "",
    val authUid: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CollaborationRequest(
    @DocumentId val id: String = "",
    val postId: String = "",
    val postImageBase64: String = "",
    val postCaption: String = "",
    val fromUserId: String = "",
    val fromUsername: String = "",
    val fromDisplayName: String = "",
    val fromAvatarBase64: String = "",
    val toUserId: String = "",
    val toUsername: String = "",
    val toDisplayName: String = "",
    val requestType: String = "COLLABORATION",
    val status: String = "PENDING",
    val authUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PushNotificationEvent(
    @DocumentId val id: String = "",
    val recipientUserId: String = "",
    val senderUserId: String = "",
    val senderUsername: String = "",
    val senderDisplayName: String = "",
    val type: String = "NEW_MESSAGE",
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val read: Boolean = false,
    val delivered: Boolean = false,
    val authUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryHighlight(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authUid: String = "",
    val title: String = "",
    val coverImageUrl: String = "",
    val coverImageBase64: String = "",
    val postIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val displayCoverSource: String
        get() = coverImageUrl.ifBlank { coverImageBase64 }
}

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authUid: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarBase64: String = "",
    val imageUrl: String = "",
    val imageStoragePath: String = "",
    val imageBase64: String = "",
    val caption: String = "",
    val locationTag: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
) {
    @get:Exclude
    val displayImageSource: String
        get() = imageUrl.ifBlank { imageBase64 }

    @get:Exclude
    val isExpired: Boolean
        get() {
            val expMs = expiresAt?.toDate()?.time ?: return false
            return System.currentTimeMillis() > expMs
        }
}

@Keep
@IgnoreExtraProperties
data class StoryView(
    @DocumentId val id: String = "",
    val storyId: String = "",
    val viewerUserId: String = "",
    val viewerUsername: String = "",
    val viewerDisplayName: String = "",
    val viewerAvatarBase64: String = "",
    val authUid: String = "",
    @ServerTimestamp val viewedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}


