package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.ImageUtils
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.theme.LuminaEmerald
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class MessagesFilterTab(val label: String) {
    ALL("All Chats"),
    FOLLOWED("Followed")
}

private enum class NewChatPickerTab(val label: String) {
    FOLLOWED("Following"),
    ALL_USERS("All Users")
}

@Composable
fun MessagesScreen(
    currentProfile: UserProfile,
    viewModel: LuminaViewModel,
    onOpenUserProfile: (String) -> Unit,
    onNavigateSearch: () -> Unit = {},
    onBackToHome: () -> Unit
) {
    val conversationsState by viewModel.conversationsState.collectAsState()
    val activeConversationId by viewModel.activeConversationId.collectAsState()
    val activeMessagesState by viewModel.activeMessagesState.collectAsState()
    val registeredUsers by viewModel.registeredUsersState.collectAsState()
    val allFollows by viewModel.allFollowsState.collectAsState()

    val usersById = remember(registeredUsers) {
        registeredUsers.associateBy { it.userId }
    }

    val followedUserIds = remember(allFollows, currentProfile.userId) {
        allFollows
            .filter { it.followerId == currentProfile.userId }
            .map { it.followingId }
            .toSet()
    }

    val followerUserIds = remember(allFollows, currentProfile.userId) {
        allFollows
            .filter { it.followingId == currentProfile.userId }
            .map { it.followerId }
            .toSet()
    }

    val activeConversation = remember(conversationsState, activeConversationId) {
        val list = (conversationsState as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == activeConversationId }
    }

    if (activeConversation != null) {
        val peerId = activeConversation.peerIdFor(currentProfile.userId)
        val livePeer = usersById[peerId]
        val isFollowingPeer = peerId in followedUserIds
        val isFollowedByPeer = peerId in followerUserIds

        IndividualChatScreen(
            conversation = activeConversation,
            livePeer = livePeer,
            isFollowingPeer = isFollowingPeer,
            isFollowedByPeer = isFollowedByPeer,
            messagesState = activeMessagesState,
            currentUserId = currentProfile.userId,
            onSendMessage = { text, img ->
                viewModel.sendChatMessage(activeConversation, text, img)
            },
            onTypingChanged = { isTyping ->
                viewModel.updateTypingStatus(activeConversation, isTyping)
            },
            onMarkMessagesRead = { msgs ->
                viewModel.markConversationRead(activeConversation, msgs)
            },
            onDeleteMessage = { msg ->
                viewModel.deleteChatMessage(activeConversation.id, msg.id)
            },
            onToggleFollowPeer = {
                if (peerId.isNotBlank()) {
                    viewModel.toggleFollow(peerId)
                }
            },
            onOpenPeerProfile = {
                if (peerId.isNotBlank()) {
                    onOpenUserProfile(peerId)
                }
            },
            onBack = { viewModel.closeConversation() }
        )
    } else {
        BackHandler { onBackToHome() }
        ConversationListScreen(
            currentProfile = currentProfile,
            conversationsState = conversationsState,
            registeredUsers = registeredUsers,
            usersById = usersById,
            followedUserIds = followedUserIds,
            followerUserIds = followerUserIds,
            onSelectConversation = { conv -> viewModel.openConversation(conv.id) },
            onDeleteConversation = { conv -> viewModel.deleteConversation(conv.id) },
            onStartConversationWithUser = { targetUser ->
                viewModel.startOrOpenDirectConversation(
                    currentProfile = currentProfile,
                    peerProfile = targetUser,
                    onReady = {}
                )
            },
            onNavigateSearch = onNavigateSearch
        )
    }
}

@Composable
private fun ConversationListScreen(
    currentProfile: UserProfile,
    conversationsState: UiState<List<Conversation>>,
    registeredUsers: List<UserProfile>,
    usersById: Map<String, UserProfile>,
    followedUserIds: Set<String>,
    followerUserIds: Set<String>,
    onSelectConversation: (Conversation) -> Unit,
    onDeleteConversation: (Conversation) -> Unit,
    onStartConversationWithUser: (UserProfile) -> Unit,
    onNavigateSearch: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilterTab by remember { mutableStateOf(MessagesFilterTab.ALL) }
    var showNewChatDialog by remember { mutableStateOf(false) }

    val followedUsers = remember(registeredUsers, followedUserIds, currentProfile.userId) {
        registeredUsers.filter {
            it.userId != currentProfile.userId &&
                it.userId in followedUserIds &&
                it.username.isNotBlank()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .testTag("messages_screen_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Messages",
                    color = colorScheme.onBackground,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )

                GlassCircleIconButton(
                    icon = Icons.Filled.AddComment,
                    contentDescription = "New message",
                    onClick = { showNewChatDialog = true },
                    size = 40.dp,
                    modifier = Modifier.testTag("new_conversation_button")
                )
            }

            // Quick 1-on-1 Chat Strip for Followed Users
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.People,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Following",
                            color = colorScheme.onBackground,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = if (followedUsers.isEmpty()) "Find people" else "New",
                        color = colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (followedUsers.isEmpty()) {
                                    onNavigateSearch()
                                } else {
                                    showNewChatDialog = true
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("messages_followed_strip_action")
                    )
                }

                if (followedUsers.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, colorScheme.outline, RoundedCornerShape(18.dp))
                            .clickable(onClick = onNavigateSearch)
                            .testTag("no_followed_users_chat_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PersonSearch,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Follow people to message",
                                        color = colorScheme.onSurface,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "People you follow appear here.",
                                        color = colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Discover",
                                color = colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("followed_users_quick_chat_row"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(followedUsers, key = { it.userId }) { followedUser ->
                            val isMutual = followedUser.userId in followerUserIds
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onStartConversationWithUser(followedUser) }
                                    .padding(vertical = 4.dp)
                                    .testTag("quick_chat_followed_${followedUser.userId}")
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    LuminaAvatar(
                                        avatarData = followedUser.avatarBase64,
                                        displayName = followedUser.displayName.ifBlank { followedUser.username },
                                        size = 54.dp,
                                        showBorderRing = true
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(if (isMutual) LuminaEmerald else colorScheme.primary)
                                            .border(2.dp, colorScheme.background, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Chat",
                                            tint = Color.White,
                                            modifier = Modifier.size(9.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = followedUser.displayName.ifBlank { followedUser.username },
                                    color = colorScheme.onBackground,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "@${followedUser.username}",
                                    color = colorScheme.primary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                // Search Bar + Filter Tabs
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = "Search",
                            tint = colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_conversations_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MessagesFilterTab.entries.forEach { tab ->
                        val selected = selectedFilterTab == tab
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) colorScheme.primary else colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedFilterTab = tab }
                                .border(
                                    1.dp,
                                    if (selected) colorScheme.primary else colorScheme.outline,
                                    RoundedCornerShape(50)
                                )
                                .testTag("messages_filter_tab_${tab.name.lowercase()}")
                        ) {
                            Text(
                                text = tab.label,
                                color = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (conversationsState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colorScheme.primary)
                        }
                    }

                    is UiState.Error -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = conversationsState.message,
                                color = colorScheme.error
                            )
                        }
                    }

                    is UiState.Success -> {
                        val filtered = remember(
                            conversationsState.data,
                            searchQuery,
                            selectedFilterTab,
                            followedUserIds,
                            usersById,
                            currentProfile.userId
                        ) {
                            conversationsState.data.filter { conv ->
                                val peerId = conv.peerIdFor(currentProfile.userId)
                                val livePeer = usersById[peerId]
                                val peerName = (livePeer?.displayName?.ifBlank { null }
                                    ?: conv.peerDisplayNameFor(currentProfile.userId))
                                val peerHandle = (livePeer?.username?.ifBlank { null }
                                    ?: conv.peerUsernameFor(currentProfile.userId))

                                val matchesTab = when (selectedFilterTab) {
                                    MessagesFilterTab.ALL -> true
                                    MessagesFilterTab.FOLLOWED -> peerId in followedUserIds
                                }

                                val matchesSearch = if (searchQuery.isBlank()) {
                                    true
                                } else {
                                    peerName.contains(searchQuery, ignoreCase = true) ||
                                        peerHandle.contains(searchQuery, ignoreCase = true) ||
                                        conv.lastMessageText.contains(searchQuery, ignoreCase = true)
                                }

                                matchesTab && matchesSearch
                            }
                        }

                        if (filtered.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 110.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(colorScheme.surface)
                                        .border(1.dp, colorScheme.outline, RoundedCornerShape(24.dp))
                                        .padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = if (selectedFilterTab == MessagesFilterTab.FOLLOWED) {
                                            Icons.Outlined.PeopleOutline
                                        } else {
                                            Icons.Outlined.ChatBubbleOutline
                                        },
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (searchQuery.isNotBlank()) {
                                            "No matching conversations"
                                        } else if (selectedFilterTab == MessagesFilterTab.FOLLOWED) {
                                            "No chats with followed users yet"
                                        } else {
                                            "No messages yet"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Start a conversation with someone.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(
                                        onClick = { showNewChatDialog = true },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colorScheme.primary,
                                            contentColor = colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("start_new_message_button")
                                    ) {
                                        Text(
                                            text = "New message",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("conversations_lazy_column"),
                                contentPadding = PaddingValues(bottom = 114.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filtered, key = { it.id }) { conv ->
                                    val peerId = conv.peerIdFor(currentProfile.userId)
                                    val livePeer = usersById[peerId]
                                    val isFollowingPeer = peerId in followedUserIds
                                    val isMutualFollow = isFollowingPeer && (peerId in followerUserIds)
                                    ConversationRowItem(
                                        conversation = conv,
                                        livePeer = livePeer,
                                        currentUserId = currentProfile.userId,
                                        isFollowingPeer = isFollowingPeer,
                                        isMutualFollow = isMutualFollow,
                                        onClick = { onSelectConversation(conv) },
                                        onDelete = { onDeleteConversation(conv) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewChatDialog) {
        var dialogTab by remember {
            mutableStateOf(
                if (followedUsers.isNotEmpty()) NewChatPickerTab.FOLLOWED else NewChatPickerTab.ALL_USERS
            )
        }
        var dialogQuery by remember { mutableStateOf("") }

        val candidateUsers = remember(
            registeredUsers,
            followedUsers,
            dialogTab,
            dialogQuery,
            currentProfile.userId
        ) {
            val baseList = when (dialogTab) {
                NewChatPickerTab.FOLLOWED -> followedUsers
                NewChatPickerTab.ALL_USERS -> registeredUsers.filter {
                    it.userId != currentProfile.userId && it.username.isNotBlank()
                }
            }
            if (dialogQuery.isBlank()) {
                baseList
            } else {
                baseList.filter {
                    it.username.contains(dialogQuery, ignoreCase = true) ||
                        it.displayName.contains(dialogQuery, ignoreCase = true)
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showNewChatDialog = false },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurface,
            title = {
                Text("New message", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NewChatPickerTab.entries.forEach { tab ->
                            val selected = dialogTab == tab
                            val count = if (tab == NewChatPickerTab.FOLLOWED) {
                                followedUsers.size
                            } else {
                                registeredUsers.count { it.userId != currentProfile.userId && it.username.isNotBlank() }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) colorScheme.primary else colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { dialogTab = tab }
                            ) {
                                Text(
                                    text = "${tab.label} ($count)",
                                    color = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = dialogQuery,
                        onValueChange = { dialogQuery = it },
                        placeholder = { Text("Search people", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (candidateUsers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (dialogTab == NewChatPickerTab.FOLLOWED) {
                                        "No matching people."
                                    } else {
                                        "No users found."
                                    },
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                                if (dialogTab == NewChatPickerTab.FOLLOWED) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(onClick = { dialogTab = NewChatPickerTab.ALL_USERS }) {
                                        Text("Show all", color = colorScheme.primary)
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.height(240.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(candidateUsers, key = { it.userId }) { user ->
                                val isFollowing = user.userId in followedUserIds
                                val isMutual = isFollowing && (user.userId in followerUserIds)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colorScheme.surfaceVariant)
                                        .clickable {
                                            showNewChatDialog = false
                                            onStartConversationWithUser(user)
                                        }
                                        .padding(10.dp)
                                        .testTag("new_chat_user_item_${user.userId}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        LuminaAvatar(
                                            avatarData = user.avatarBase64,
                                            displayName = user.displayName.ifBlank { user.username },
                                            size = 40.dp,
                                            showBorderRing = isFollowing
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = user.displayName.ifBlank { user.username },
                                                color = colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = "@${user.username}",
                                                    color = colorScheme.primary,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (isMutual) {
                                                    Text(
                                                        text = "• Mutual",
                                                        color = LuminaEmerald,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                } else if (isFollowing) {
                                                    Text(
                                                        text = "• Following",
                                                        color = colorScheme.onSurfaceVariant,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Start Chat",
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChatDialog = false }) {
                    Text("Close", color = colorScheme.primary)
                }
            }
        )
    }
}

@Composable
private fun ConversationRowItem(
    conversation: Conversation,
    livePeer: UserProfile?,
    currentUserId: String,
    isFollowingPeer: Boolean,
    isMutualFollow: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val peerDisplayName = (livePeer?.displayName?.ifBlank { null }
        ?: conversation.peerDisplayNameFor(currentUserId)).ifBlank {
        conversation.peerUsernameFor(currentUserId).ifBlank { "User" }
    }
    val peerUsername = (livePeer?.username?.ifBlank { null }
        ?: conversation.peerUsernameFor(currentUserId))
    val peerAvatar = if (!livePeer?.avatarBase64.isNullOrBlank()) {
        livePeer?.avatarBase64.orEmpty()
    } else {
        conversation.peerAvatarFor(currentUserId)
    }

    val isPeerTyping = conversation.peerTypingFor(currentUserId)
    val unreadCount = conversation.unreadCountFor(currentUserId).coerceAtLeast(0)
    val isLastMessageMine = conversation.lastSenderId == currentUserId &&
        conversation.lastMessageText.isNotBlank()

    val lastPreview = when {
        isPeerTyping -> "is typing..."
        conversation.lastMessageText.isBlank() -> "Tap to send the first message..."
        isLastMessageMine -> "You: ${conversation.lastMessageText}"
        else -> conversation.lastMessageText
    }

    val rowTimestampText = remember(conversation.updatedAt, conversation.createdAt) {
        formatConversationRowTime(conversation.updatedAt ?: conversation.createdAt)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (unreadCount > 0) 1.4.dp else 1.dp,
                color = if (unreadCount > 0) colorScheme.primary.copy(alpha = 0.55f) else colorScheme.outline,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .testTag("conversation_row_${conversation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LuminaAvatar(
                avatarData = peerAvatar,
                displayName = peerDisplayName,
                size = 50.dp,
                showBorderRing = isFollowingPeer || unreadCount > 0
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = peerDisplayName,
                            color = colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isMutualFollow) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = LuminaEmerald.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Mutual",
                                    color = LuminaEmerald,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else if (isFollowingPeer) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Following",
                                    color = colorScheme.primary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = rowTimestampText,
                        color = if (unreadCount > 0) colorScheme.primary else colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = if (unreadCount > 0) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (peerUsername.isNotBlank()) {
                    Text(
                        text = "@$peerUsername",
                        fontSize = 11.sp,
                        color = colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (isPeerTyping) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("conversation_row_typing_${conversation.id}")
                        ) {
                            AnimatedTypingDots(dotSize = 5.dp, dotColor = colorScheme.primary)
                            Text(
                                text = "is typing...",
                                fontSize = 13.sp,
                                color = colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isLastMessageMine) {
                                Icon(
                                    imageVector = if (conversation.lastMessageRead) Icons.Filled.DoneAll else Icons.Filled.Done,
                                    contentDescription = if (conversation.lastMessageRead) "Read" else "Sent",
                                    tint = if (conversation.lastMessageRead) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = lastPreview,
                                fontSize = 13.sp,
                                color = if (unreadCount > 0) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                                fontWeight = if (unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.primary,
                            modifier = Modifier.testTag("conversation_unread_badge_${conversation.id}")
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                color = colorScheme.onPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(32.dp)
                    .testTag("delete_conversation_${conversation.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete conversation",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun IndividualChatScreen(
    conversation: Conversation,
    livePeer: UserProfile?,
    isFollowingPeer: Boolean,
    isFollowedByPeer: Boolean,
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    onSendMessage: (String, String) -> Unit,
    onTypingChanged: (Boolean) -> Unit = {},
    onMarkMessagesRead: (List<ChatMessage>) -> Unit = {},
    onDeleteMessage: (ChatMessage) -> Unit,
    onToggleFollowPeer: () -> Unit,
    onOpenPeerProfile: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        onTypingChanged(false)
        onBack()
    }

    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var messageInput by remember { mutableStateOf("") }
    var pendingPhotoBase64 by remember { mutableStateOf("") }

    val isPeerTyping = conversation.peerTypingFor(currentUserId)

    LaunchedEffect(messageInput, conversation.id) {
        if (messageInput.isNotBlank()) {
            onTypingChanged(true)
            delay(3500L)
            onTypingChanged(false)
        } else {
            onTypingChanged(false)
        }
    }

    DisposableEffect(conversation.id) {
        onDispose {
            onTypingChanged(false)
        }
    }

    val peerDisplayName = (livePeer?.displayName?.ifBlank { null }
        ?: conversation.peerDisplayNameFor(currentUserId)).ifBlank {
        conversation.peerUsernameFor(currentUserId).ifBlank { "User" }
    }
    val peerUsername = (livePeer?.username?.ifBlank { null }
        ?: conversation.peerUsernameFor(currentUserId))
    val peerAvatar = if (!livePeer?.avatarBase64.isNullOrBlank()) {
        livePeer?.avatarBase64.orEmpty()
    } else {
        conversation.peerAvatarFor(currentUserId)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val b64 = ImageUtils.uriToCompressedBase64(context, uri, maxDimension = 720, quality = 78)
                if (!b64.isNullOrBlank()) {
                    pendingPhotoBase64 = b64
                }
            }
        }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val lastOutgoingMessageId = remember(messages, currentUserId) {
        messages.lastOrNull { it.senderId == currentUserId }?.id
    }

    // Automatically persist read receipts to Firestore when viewing incoming unread messages
    LaunchedEffect(
        conversation.id,
        messages,
        conversation.unreadCountFor(currentUserId),
        conversation.lastMessageRead
    ) {
        val hasUnreadIncoming = messages.any { it.senderId != currentUserId && !it.readByRecipient }
        val needsConvSync = conversation.unreadCountFor(currentUserId) > 0 ||
            (conversation.lastSenderId.isNotBlank() &&
                conversation.lastSenderId != currentUserId &&
                !conversation.lastMessageRead)
        if (hasUnreadIncoming || needsConvSync) {
            onMarkMessagesRead(messages)
        }
    }

    LaunchedEffect(messages.size, isPeerTyping) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .testTag("individual_chat_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Chat Top Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Messages",
                            tint = colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenPeerProfile)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LuminaAvatar(
                            avatarData = peerAvatar,
                            displayName = peerDisplayName,
                            size = 40.dp,
                            showBorderRing = isFollowingPeer
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = peerDisplayName,
                                color = colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isPeerTyping) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.testTag("chat_header_typing_status")
                                ) {
                                    AnimatedTypingDots(dotSize = 4.dp, dotColor = colorScheme.primary)
                                    Text(
                                        text = "is typing...",
                                        fontSize = 11.sp,
                                        color = colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else {
                                Text(
                                    text = buildString {
                                        if (peerUsername.isNotBlank()) {
                                            append("@$peerUsername")
                                        }
                                        val statusLabel = when {
                                            isFollowingPeer && isFollowedByPeer -> "Mutual"
                                            isFollowingPeer -> "Following"
                                            isFollowedByPeer -> "Follows you"
                                            else -> ""
                                        }
                                        if (statusLabel.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append(statusLabel)
                                        }
                                    },
                                    fontSize = 11.sp,
                                    color = if (isFollowingPeer && isFollowedByPeer) {
                                        LuminaEmerald
                                    } else {
                                        colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isFollowingPeer) colorScheme.surfaceVariant else colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onToggleFollowPeer)
                        .border(
                            1.dp,
                            if (isFollowingPeer) colorScheme.outline else colorScheme.primary,
                            RoundedCornerShape(50)
                        )
                        .testTag("chat_header_follow_button")
                ) {
                    Text(
                        text = if (isFollowingPeer) "Following" else "Follow",
                        color = if (isFollowingPeer) colorScheme.onSurface else colorScheme.onPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.6f))

        // Real-Time Messages Stream
        when (messagesState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colorScheme.primary)
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = messagesState.message,
                        color = colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }

            is UiState.Success -> {
                if (messages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(22.dp))
                                .background(colorScheme.surface)
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(22.dp))
                                .padding(24.dp)
                        ) {
                            LuminaAvatar(
                                avatarData = peerAvatar,
                                displayName = peerDisplayName,
                                size = 64.dp,
                                showBorderRing = true
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Chat with $peerDisplayName",
                                color = colorScheme.onSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (peerUsername.isNotBlank()) {
                                Text(
                                    text = "@$peerUsername",
                                    color = colorScheme.primary,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Say hello",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .testTag("chat_messages_lazy_column"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            count = messages.size,
                            key = { idx -> messages[idx].id.ifBlank { "msg_$idx" } }
                        ) { index ->
                            val msg = messages[index]
                            val currentDayKey = messageDayKey(msg.createdAt)
                            val previousDayKey = if (index > 0) messageDayKey(messages[index - 1].createdAt) else null
                            val showDateDivider = currentDayKey.isNotBlank() && currentDayKey != previousDayKey
                            val isMine = msg.senderId == currentUserId

                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (showDateDivider) {
                                    ChatDateDividerPill(
                                        label = formatMessageDateHeader(msg.createdAt),
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    )
                                }

                                ChatBubbleItem(
                                    message = msg,
                                    isMine = isMine,
                                    isLatestOutgoingMessage = isMine && msg.id == lastOutgoingMessageId,
                                    peerAvatar = peerAvatar,
                                    peerDisplayName = peerDisplayName,
                                    onDeleteMessage = if (isMine) {
                                        { onDeleteMessage(msg) }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Real-time 'is typing...' indicator banner above composer
        AnimatedVisibility(
            visible = isPeerTyping,
            enter = fadeIn(animationSpec = tween(180)) + expandVertically(),
            exit = fadeOut(animationSpec = tween(150)) + shrinkVertically()
        ) {
            PeerTypingIndicatorBar(
                peerAvatar = peerAvatar,
                peerDisplayName = peerDisplayName,
                peerUsername = peerUsername
            )
        }

        // Message Composer Bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 88.dp),
            color = colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.5f))

                if (pendingPhotoBase64.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colorScheme.surfaceVariant)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LuminaPhotoImage(
                                imageData = pendingPhotoBase64,
                                contentDescription = "Selected photo attachment",
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                text = "Photo attached",
                                color = colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = { pendingPhotoBase64 = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove attached photo",
                                tint = colorScheme.onSurface
                            )
                        }
                    }
                }

                val canSend = messageInput.isNotBlank() || pendingPhotoBase64.isNotBlank()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("chat_attach_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = "Share Image",
                            tint = colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it },
                        placeholder = {
                            Text(
                                text = "Message...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            if (canSend) {
                                val textToSend = messageInput.trim()
                                val photoToSend = pendingPhotoBase64
                                messageInput = ""
                                pendingPhotoBase64 = ""
                                onSendMessage(textToSend, photoToSend)
                            }
                        },
                        enabled = canSend,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) colorScheme.primary else colorScheme.surfaceVariant
                            )
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send Message",
                            tint = if (canSend) colorScheme.onPrimary else colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatDateDividerPill(
    label: String,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = colorScheme.surfaceVariant.copy(alpha = 0.85f),
            modifier = Modifier.border(
                width = 0.75.dp,
                color = colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(50)
            )
        ) {
            Text(
                text = label,
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessage,
    isMine: Boolean,
    isLatestOutgoingMessage: Boolean = false,
    peerAvatar: String,
    peerDisplayName: String,
    onDeleteMessage: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val timeLabel = remember(message.createdAt) {
        formatMessageClockTime(message.createdAt)
    }
    val seenTimeLabel = remember(message.readAt, message.createdAt) {
        formatMessageClockTime(message.readAt ?: message.createdAt)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_message_bubble_${message.id}"),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
        ) {
            if (!isMine) {
                LuminaAvatar(
                    avatarData = peerAvatar,
                    displayName = peerDisplayName,
                    size = 28.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
            }

            Surface(
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = if (isMine) 20.dp else 4.dp,
                    bottomEnd = if (isMine) 4.dp else 20.dp
                ),
                color = if (isMine) colorScheme.primary else colorScheme.surfaceVariant,
                modifier = Modifier.widthIn(max = 300.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    AnimatedVisibility(visible = message.imageBase64.isNotBlank()) {
                        LuminaPhotoImage(
                            imageData = message.imageBase64,
                            contentDescription = "Shared photo",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .padding(bottom = if (message.text.isNotBlank()) 8.dp else 0.dp),
                            contentScale = ContentScale.Crop
                        )
                    }

                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isMine) colorScheme.onPrimary else colorScheme.onSurface,
                            fontWeight = if (isMine) FontWeight.Medium else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(start = if (!isMine) 36.dp else 0.dp)
        ) {
            Text(
                text = timeLabel,
                fontSize = 10.sp,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("chat_message_time_${message.id}")
            )
            if (isMine) {
                Icon(
                    imageVector = if (message.readByRecipient) Icons.Filled.DoneAll else Icons.Filled.Done,
                    contentDescription = if (message.readByRecipient) "Read" else "Sent",
                    tint = if (message.readByRecipient) colorScheme.primary else colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(14.dp)
                        .testTag("chat_message_receipt_${message.id}")
                )
                if (isLatestOutgoingMessage) {
                    Text(
                        text = if (message.readByRecipient) "Seen · $seenTimeLabel" else "Sent",
                        color = if (message.readByRecipient) colorScheme.primary else colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = if (message.readByRecipient) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag("chat_latest_read_receipt_label")
                    )
                }
                if (onDeleteMessage != null) {
                    Text(
                        text = "Delete",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onDeleteMessage)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                            .testTag("delete_chat_message_${message.id}")
                    )
                }
            }
        }
    }
}

private fun formatMessageClockTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "Sending..."
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

private fun formatConversationRowTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return ""
    val msgCal = Calendar.getInstance().apply { time = date }
    val nowCal = Calendar.getInstance()
    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            msgCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) -> {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        }
        msgCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            msgCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR) -> {
            "Yesterday"
        }
        msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) -> {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        }
        else -> {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
        }
    }
}

private fun formatMessageDateHeader(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "Today"
    val msgCal = Calendar.getInstance().apply { time = date }
    val nowCal = Calendar.getInstance()
    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            msgCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) -> "Today"
        msgCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            msgCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
    }
}

private fun messageDayKey(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return ""
    val cal = Calendar.getInstance().apply { time = date }
    return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
}

@Composable
private fun PeerTypingIndicatorBar(
    peerAvatar: String,
    peerDisplayName: String,
    peerUsername: String
) {
    val colorScheme = MaterialTheme.colorScheme
    val labelPrefix = if (peerUsername.isNotBlank()) {
        "@$peerUsername"
    } else {
        peerDisplayName
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("chat_typing_indicator"),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LuminaAvatar(
                avatarData = peerAvatar,
                displayName = peerDisplayName,
                size = 24.dp,
                showBorderRing = false
            )

            Surface(
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomEnd = 16.dp,
                    bottomStart = 4.dp
                ),
                color = colorScheme.surfaceVariant,
                modifier = Modifier.border(
                    1.dp,
                    colorScheme.primary.copy(alpha = 0.35f),
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomEnd = 16.dp,
                        bottomStart = 4.dp
                    )
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedTypingDots(dotSize = 6.dp, dotColor = colorScheme.primary)
                    Text(
                        text = "$labelPrefix is typing...",
                        color = colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedTypingDots(
    dotSize: androidx.compose.ui.unit.Dp = 6.dp,
    dotColor: Color = MaterialTheme.colorScheme.primary
) {
    val infiniteTransition = rememberInfiniteTransition(label = "typingDotsTransition")
    val dot1Alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, delayMillis = 0),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1Alpha"
    )
    val dot2Alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, delayMillis = 150),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2Alpha"
    )
    val dot3Alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, delayMillis = 300),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3Alpha"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(dot1Alpha, dot2Alpha, dot3Alpha).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .scale(0.85f + 0.25f * alpha)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}
