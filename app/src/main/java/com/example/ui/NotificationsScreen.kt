package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CollaborationRequest
import com.example.data.Post
import com.example.data.PushNotificationEvent
import com.example.data.UserProfile
import com.example.notifications.LuminaNotificationHelper
import com.example.ui.theme.LuminaRedBadge

private enum class NotificationFilter(val label: String) {
    ALL("All"),
    LIKES("Likes"),
    FOLLOWERS("Followers"),
    COLLABORATIONS("Collaborations"),
    MESSAGES("Messages")
}

@Composable
fun NotificationsScreen(
    currentProfile: UserProfile,
    notifications: List<PushNotificationEvent>,
    collaborationRequests: List<CollaborationRequest>,
    posts: List<Post>,
    registeredUsers: List<UserProfile>,
    followedUserIds: Set<String>,
    onMarkNotificationRead: (String) -> Unit,
    onMarkAllNotificationsRead: () -> Unit,
    onRespondCollabRequest: (CollaborationRequest, Boolean) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colorScheme = MaterialTheme.colorScheme
    var selectedFilter by remember { mutableStateOf(NotificationFilter.ALL) }

    val usersById = remember(registeredUsers) {
        registeredUsers.associateBy { it.userId }
    }
    val postsById = remember(posts) {
        posts.associateBy { it.id }
    }

    val incomingCollabRequests = remember(collaborationRequests, currentProfile.userId) {
        collaborationRequests.filter { it.toUserId == currentProfile.userId }
    }
    val pendingCollabRequests = remember(incomingCollabRequests) {
        incomingCollabRequests.filter { it.status == "PENDING" }
    }
    val collabStatusByPostAndSender = remember(incomingCollabRequests) {
        incomingCollabRequests.associateBy { "${it.postId}_${it.fromUserId}" }
    }

    val unreadCount = remember(notifications) {
        notifications.count { !it.read }
    }
    val likesCount = remember(notifications) {
        notifications.count { it.type == LuminaNotificationHelper.TYPE_POST_LIKE }
    }
    val followersCount = remember(notifications) {
        notifications.count { it.type == LuminaNotificationHelper.TYPE_NEW_FOLLOWER }
    }
    val collabsCount = remember(notifications, pendingCollabRequests) {
        maxOf(
            pendingCollabRequests.size,
            notifications.count { it.type == LuminaNotificationHelper.TYPE_COLLABORATION_REQUEST }
        )
    }
    val messagesCount = remember(notifications) {
        notifications.count { it.type == LuminaNotificationHelper.TYPE_NEW_MESSAGE }
    }

    val filteredNotifications = remember(notifications, selectedFilter) {
        when (selectedFilter) {
            NotificationFilter.ALL -> notifications
            NotificationFilter.LIKES -> notifications.filter { it.type == LuminaNotificationHelper.TYPE_POST_LIKE }
            NotificationFilter.FOLLOWERS -> notifications.filter { it.type == LuminaNotificationHelper.TYPE_NEW_FOLLOWER }
            NotificationFilter.COLLABORATIONS -> notifications.filter {
                it.type == LuminaNotificationHelper.TYPE_COLLABORATION_REQUEST
            }
            NotificationFilter.MESSAGES -> notifications.filter { it.type == LuminaNotificationHelper.TYPE_NEW_MESSAGE }
        }
    }

    val showPendingCollabsSection = (selectedFilter == NotificationFilter.ALL ||
        selectedFilter == NotificationFilter.COLLABORATIONS) && pendingCollabRequests.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .navigationBarsPadding()
            .testTag("notifications_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("notifications_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Notifications",
                            color = colorScheme.onSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (unreadCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = LuminaRedBadge
                            ) {
                                Text(
                                    text = if (unreadCount > 99) "99+" else "$unreadCount new",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (unreadCount > 0) {
                        TextButton(
                            onClick = onMarkAllNotificationsRead,
                            modifier = Modifier.testTag("notifications_mark_all_read_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Mark read",
                                color = colorScheme.primary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Category Filter Chips
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(NotificationFilter.entries) { filter ->
                        val isSelected = selectedFilter == filter
                        val chipCount = when (filter) {
                            NotificationFilter.ALL -> notifications.size + pendingCollabRequests.size
                            NotificationFilter.LIKES -> likesCount
                            NotificationFilter.FOLLOWERS -> followersCount
                            NotificationFilter.COLLABORATIONS -> collabsCount
                            NotificationFilter.MESSAGES -> messagesCount
                        }
                        val chipLabel = if (chipCount > 0 && filter != NotificationFilter.ALL) {
                            "${filter.label} ($chipCount)"
                        } else {
                            filter.label
                        }

                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = chipLabel,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colorScheme.primary,
                                selectedLabelColor = colorScheme.onPrimary,
                                containerColor = colorScheme.surfaceVariant,
                                labelColor = colorScheme.onSurfaceVariant
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = colorScheme.outlineVariant,
                                selectedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.testTag("notifications_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }

        // Main Scrollable Notifications List
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            if (!showPendingCollabsSection && filteredNotifications.isEmpty()) {
                NotificationsEmptyState(
                    filter = selectedFilter,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("notifications_lazy_list"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showPendingCollabsSection) {
                        item(key = "pending_collabs_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Pending Collaboration Requests",
                                    color = colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${pendingCollabRequests.size} pending",
                                        color = colorScheme.onPrimaryContainer,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        items(
                            items = pendingCollabRequests,
                            key = { "pending_collab_${it.id}" }
                        ) { request ->
                            val liveSender = usersById[request.fromUserId]
                            val linkedPost = postsById[request.postId]
                            PendingCollaborationCard(
                                request = request,
                                liveSender = liveSender,
                                linkedPost = linkedPost,
                                onAccept = { onRespondCollabRequest(request, true) },
                                onDecline = { onRespondCollabRequest(request, false) },
                                onOpenSenderProfile = { onOpenUserProfile(request.fromUserId) },
                                onOpenPost = {
                                    if (request.postId.isNotBlank()) {
                                        onOpenPost(request.postId)
                                    }
                                }
                            )
                        }

                        if (filteredNotifications.isNotEmpty()) {
                            item(key = "recent_activity_header") {
                                Text(
                                    text = "Recent Activity",
                                    color = colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                                )
                            }
                        }
                    }

                    items(
                        items = filteredNotifications,
                        key = { "notif_${it.id}" }
                    ) { event ->
                        val liveSender = usersById[event.senderUserId]
                        val linkedPost = if (event.type == LuminaNotificationHelper.TYPE_POST_LIKE ||
                            event.type == LuminaNotificationHelper.TYPE_COLLABORATION_REQUEST
                        ) {
                            postsById[event.targetId]
                        } else {
                            null
                        }
                        val matchedCollab = if (event.type == LuminaNotificationHelper.TYPE_COLLABORATION_REQUEST) {
                            collabStatusByPostAndSender["${event.targetId}_${event.senderUserId}"]
                        } else {
                            null
                        }

                        NotificationActivityRow(
                            event = event,
                            liveSender = liveSender,
                            linkedPost = linkedPost,
                            matchedCollabRequest = matchedCollab,
                            isFollowingSender = event.senderUserId in followedUserIds,
                            onToggleFollowSender = { onToggleFollow(event.senderUserId) },
                            onAcceptCollab = matchedCollab?.takeIf { it.status == "PENDING" }?.let { req ->
                                {
                                    onMarkNotificationRead(event.id)
                                    onRespondCollabRequest(req, true)
                                }
                            },
                            onDeclineCollab = matchedCollab?.takeIf { it.status == "PENDING" }?.let { req ->
                                {
                                    onMarkNotificationRead(event.id)
                                    onRespondCollabRequest(req, false)
                                }
                            },
                            onClick = {
                                if (!event.read) {
                                    onMarkNotificationRead(event.id)
                                }
                                when (event.type) {
                                    LuminaNotificationHelper.TYPE_POST_LIKE,
                                    LuminaNotificationHelper.TYPE_COLLABORATION_REQUEST -> {
                                        if (event.targetId.isNotBlank() && postsById.containsKey(event.targetId)) {
                                            onOpenPost(event.targetId)
                                        } else if (event.senderUserId.isNotBlank()) {
                                            onOpenUserProfile(event.senderUserId)
                                        }
                                    }
                                    LuminaNotificationHelper.TYPE_NEW_FOLLOWER -> {
                                        if (event.senderUserId.isNotBlank()) {
                                            onOpenUserProfile(event.senderUserId)
                                        }
                                    }
                                    LuminaNotificationHelper.TYPE_NEW_MESSAGE -> {
                                        if (event.targetId.isNotBlank()) {
                                            onOpenConversation(event.targetId)
                                        } else if (event.senderUserId.isNotBlank()) {
                                            onOpenUserProfile(event.senderUserId)
                                        }
                                    }
                                    else -> {
                                        if (event.senderUserId.isNotBlank()) {
                                            onOpenUserProfile(event.senderUserId)
                                        }
                                    }
                                }
                            },
                            onOpenSenderProfile = {
                                if (!event.read) {
                                    onMarkNotificationRead(event.id)
                                }
                                if (event.senderUserId.isNotBlank()) {
                                    onOpenUserProfile(event.senderUserId)
                                }
                            }
                        )
                    }

                    item(key = "notifications_bottom_spacer") {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingCollaborationCard(
    request: CollaborationRequest,
    liveSender: UserProfile?,
    linkedPost: Post?,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onOpenSenderProfile: () -> Unit,
    onOpenPost: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val senderName = (liveSender?.displayName?.ifBlank { request.fromDisplayName }
        ?: request.fromDisplayName).ifBlank { request.fromUsername.ifBlank { "Creator" } }
    val senderHandle = (liveSender?.username?.ifBlank { request.fromUsername }
        ?: request.fromUsername).ifBlank { "user" }
    val senderAvatar = liveSender?.avatarBase64?.ifBlank { request.fromAvatarBase64 }
        ?: request.fromAvatarBase64
    val postPreviewSource = linkedPost?.displayImageSource?.ifBlank { request.postImageBase64 }
        ?: request.postImageBase64

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_collab_card_${request.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.clickable(onClick = onOpenSenderProfile)
                ) {
                    LuminaAvatar(
                        avatarData = senderAvatar,
                        displayName = senderName,
                        size = 46.dp,
                        showBorderRing = true
                    )
                    NotificationTypeBadgeIcon(
                        icon = Icons.Filled.GroupAdd,
                        backgroundColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenSenderProfile),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colorScheme.onSurface)) {
                                append("@$senderHandle ")
                            }
                            withStyle(SpanStyle(color = colorScheme.onSurfaceVariant)) {
                                append(
                                    if (request.requestType == "COLLABORATION") {
                                        "invited you to collaborate on a post"
                                    } else {
                                        "mentioned you in a post"
                                    }
                                )
                            }
                        },
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (request.postCaption.isNotBlank()) {
                        Text(
                            text = "\"${request.postCaption}\"",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    PostElapsedTimeText(
                        timestamp = request.createdAt,
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                }

                if (postPreviewSource.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorScheme.surfaceVariant)
                            .clickable(onClick = onOpenPost)
                    ) {
                        LuminaPhotoImage(
                            imageData = postPreviewSource,
                            contentDescription = "Collaboration post preview",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("notif_decline_collab_${request.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Decline",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Button(
                    onClick = onAccept,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("notif_accept_collab_${request.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Accept",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationActivityRow(
    event: PushNotificationEvent,
    liveSender: UserProfile?,
    linkedPost: Post?,
    matchedCollabRequest: CollaborationRequest?,
    isFollowingSender: Boolean,
    onToggleFollowSender: () -> Unit,
    onAcceptCollab: (() -> Unit)?,
    onDeclineCollab: (() -> Unit)?,
    onClick: () -> Unit,
    onOpenSenderProfile: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val senderName = (liveSender?.displayName?.ifBlank { event.senderDisplayName }
        ?: event.senderDisplayName).ifBlank { event.senderUsername.ifBlank { "Lumina User" } }
    val senderHandle = (liveSender?.username?.ifBlank { event.senderUsername }
        ?: event.senderUsername).ifBlank { "user" }
    val senderAvatar = liveSender?.avatarBase64.orEmpty()

    val badgeSpec = when (event.type) {
        LuminaNotificationHelper.TYPE_POST_LIKE -> Triple(
            Icons.Filled.Favorite,
            LuminaRedBadge,
            Color.White
        )
        LuminaNotificationHelper.TYPE_NEW_FOLLOWER -> Triple(
            Icons.Filled.PersonAddAlt1,
            colorScheme.primary,
            colorScheme.onPrimary
        )
        LuminaNotificationHelper.TYPE_COLLABORATION_REQUEST -> Triple(
            Icons.Filled.GroupAdd,
            colorScheme.tertiary,
            colorScheme.onTertiary
        )
        LuminaNotificationHelper.TYPE_NEW_MESSAGE -> Triple(
            Icons.Filled.ChatBubble,
            colorScheme.secondary,
            colorScheme.onSecondary
        )
        else -> Triple(
            Icons.Filled.NotificationsNone,
            colorScheme.primary,
            colorScheme.onPrimary
        )
    }

    val containerColor = if (!event.read) {
        colorScheme.surfaceContainerHigh
    } else {
        colorScheme.surface
    }
    val borderColor = if (!event.read) {
        colorScheme.primary.copy(alpha = 0.25f)
    } else {
        colorScheme.outlineVariant.copy(alpha = 0.55f)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("notification_item_${event.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Avatar with interaction type badge
                Box(
                    modifier = Modifier.clickable(onClick = onOpenSenderProfile)
                ) {
                    LuminaAvatar(
                        avatarData = senderAvatar,
                        displayName = senderName,
                        size = 46.dp,
                        showBorderRing = !event.read
                    )
                    NotificationTypeBadgeIcon(
                        icon = badgeSpec.first,
                        backgroundColor = badgeSpec.second,
                        contentColor = badgeSpec.third,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }

                // Interaction details
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!event.read) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primary)
                            )
                        }
                        Text(
                            text = event.title.ifBlank { senderName },
                            color = colorScheme.onSurface,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = event.body.ifBlank { "@$senderHandle interacted with you" },
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PostElapsedTimeText(
                            timestamp = event.createdAt,
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp
                        )
                        if (matchedCollabRequest != null && matchedCollabRequest.status != "PENDING") {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (matchedCollabRequest.status == "ACCEPTED") {
                                    colorScheme.primaryContainer
                                } else {
                                    colorScheme.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = if (matchedCollabRequest.status == "ACCEPTED") "Accepted" else "Declined",
                                    color = if (matchedCollabRequest.status == "ACCEPTED") {
                                        colorScheme.onPrimaryContainer
                                    } else {
                                        colorScheme.onSurfaceVariant
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Contextual trailing element (post thumbnail or Follow Back button)
                when (event.type) {
                    LuminaNotificationHelper.TYPE_NEW_FOLLOWER -> {
                        if (event.senderUserId.isNotBlank()) {
                            FeedFollowToggleButton(
                                targetUserId = event.senderUserId,
                                isFollowing = isFollowingSender,
                                compact = true,
                                onToggleFollow = onToggleFollowSender
                            )
                        }
                    }
                    LuminaNotificationHelper.TYPE_POST_LIKE,
                    LuminaNotificationHelper.TYPE_COLLABORATION_REQUEST -> {
                        val thumb = linkedPost?.displayImageSource.orEmpty()
                        if (thumb.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colorScheme.surfaceVariant)
                            ) {
                                LuminaPhotoImage(
                                    imageData = thumb,
                                    contentDescription = "Post preview",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            // Inline Accept/Decline actions if this notification refers to a still-pending collab invite
            if (onAcceptCollab != null && onDeclineCollab != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDeclineCollab,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Text("Decline", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onAcceptCollab,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Text("Accept", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationTypeBadgeIcon(
    icon: ImageVector,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(backgroundColor)
            .border(1.5.dp, colorScheme.surface, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(11.dp)
        )
    }
}

@Composable
private fun NotificationsEmptyState(
    filter: NotificationFilter,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val (icon, title, subtitle) = when (filter) {
        NotificationFilter.ALL -> Triple(
            Icons.Filled.NotificationsNone,
            "You're all caught up",
            "Likes, new followers, collaboration requests, and messages will appear here."
        )
        NotificationFilter.LIKES -> Triple(
            Icons.Filled.Favorite,
            "No likes yet",
            "Likes on your posts will appear here."
        )
        NotificationFilter.FOLLOWERS -> Triple(
            Icons.Filled.PersonAddAlt1,
            "No followers yet",
            "New followers will appear here."
        )
        NotificationFilter.COLLABORATIONS -> Triple(
            Icons.Filled.GroupAdd,
            "No requests",
            "Collaboration requests and mentions will appear here."
        )
        NotificationFilter.MESSAGES -> Triple(
            Icons.Filled.ChatBubble,
            "No messages",
            "Message alerts will appear here."
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = title,
            color = colorScheme.onSurface,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            color = colorScheme.onSurfaceVariant,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
    }
}
