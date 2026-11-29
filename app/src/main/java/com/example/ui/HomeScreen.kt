package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.example.data.CollaborationRequest
import com.example.data.FollowRelation
import com.example.data.FollowingEntry
import com.example.data.LuminaRepository
import com.example.data.Post
import com.example.data.PostComment
import com.example.data.PostLike
import com.example.data.PostReport
import com.example.data.SavedPost
import com.example.data.Story
import com.example.data.StoryView
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.theme.LuminaRedBadge
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

private enum class HomeTopTab(val title: String) {
    FEED("Feed"),
    FOLLOWING("Following")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    profile: UserProfile,
    postsState: UiState<List<Post>>,
    allLikes: List<PostLike>,
    savedPosts: List<SavedPost> = emptyList(),
    userReports: List<PostReport> = emptyList(),
    allComments: List<PostComment>,
    allFollows: List<FollowRelation>,
    followingEntries: List<FollowingEntry> = emptyList(),
    registeredUsers: List<UserProfile>,
    collaborationRequests: List<CollaborationRequest> = emptyList(),
    activeStories: List<Story> = emptyList(),
    viewedStoryIds: Set<String> = emptySet(),
    isSavingStory: Boolean = false,
    onPublishStory: (ByteArray, String, String, String, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    onDeleteStory: (String) -> Unit = {},
    onMarkStoryViewed: (Story) -> Unit = {},
    observeStoryViews: (String) -> Flow<List<StoryView>> = { flowOf(emptyList()) },
    unreadNotificationsCount: Int = 0,
    isRefreshing: Boolean = false,
    onRefreshFeed: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    initialDeepLinkPostId: String? = null,
    onConsumeDeepLinkPost: () -> Unit = {},
    onRespondCollabRequest: (CollaborationRequest, Boolean) -> Unit = { _, _ -> },
    onNavigateSearch: () -> Unit,
    onNavigateUpload: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onToggleLike: (Post) -> Unit,
    onToggleSave: (Post) -> Unit = {},
    onReportPost: (Post, String, String) -> Unit = { _, _, _ -> },
    onToggleFollow: (String) -> Unit = {},
    observePostComments: (String) -> Flow<UiState<List<PostComment>>> = { flowOf(UiState.Success(emptyList())) },
    onAddComment: (Post, String) -> Unit,
    onDeleteComment: (PostComment) -> Unit,
    onDeletePost: (Post) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val pullToRefreshState = rememberPullToRefreshState()
    var selectedTopTab by remember { mutableStateOf(HomeTopTab.FEED) }
    var isMasonryGridMode by remember { mutableStateOf(true) }
    var activeCommentPostId by remember { mutableStateOf<String?>(null) }
    var activeViewerPostId by remember { mutableStateOf<String?>(null) }
    var activeReportPostId by remember { mutableStateOf<String?>(null) }
    var showRequestsDialog by remember { mutableStateOf(false) }
    var showCreateStorySheet by remember { mutableStateOf(false) }
    var activeStoryGroupIndex by remember { mutableStateOf<Int?>(null) }

    // Automatically open deep-linked post (lumina://post/{postId} or https://lumina.app/post/{postId})
    LaunchedEffect(initialDeepLinkPostId, postsState) {
        val targetPostId = initialDeepLinkPostId ?: return@LaunchedEffect
        val loadedPosts = (postsState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (loadedPosts.any { it.id == targetPostId }) {
            activeViewerPostId = targetPostId
            onConsumeDeepLinkPost()
        }
    }

    val usersById = remember(registeredUsers) {
        registeredUsers.associateBy { it.userId }
    }

    val usersByUsername = remember(registeredUsers) {
        registeredUsers.associateBy { it.username.trim().lowercase() }
    }

    val storyGroups = remember(activeStories, usersById, profile.userId, viewedStoryIds) {
        groupActiveStoriesByAuthor(
            stories = activeStories,
            usersById = usersById,
            currentUserId = profile.userId,
            viewedStoryIds = viewedStoryIds
        )
    }

    // Pre-index likes & comments once to avoid O(N*M) list scans on every scroll frame
    val likesCountByPostId = remember(allLikes) {
        allLikes.groupingBy { it.postId }.eachCount()
    }
    val likedPostIdsByMe = remember(allLikes, profile.userId) {
        allLikes.filter { it.userId == profile.userId }.map { it.postId }.toSet()
    }
    val commentsByPostId = remember(allComments) {
        allComments.groupBy { it.postId }
    }

    val followedUserIds = remember(followingEntries, allFollows, profile.userId) {
        val fromSubCollection = followingEntries.map { it.followingId }.toSet()
        val fromGlobalIndex = allFollows
            .filter { it.followerId == profile.userId }
            .map { it.followingId }
            .toSet()
        fromSubCollection + fromGlobalIndex
    }

    val feedCreatorsStripUi = remember(registeredUsers, profile.userId, followedUserIds) {
        val creators = registeredUsers
            .filter { it.userId != profile.userId && it.username.isNotBlank() }
            .take(15)
            .map { user ->
                val displayName = user.displayName.ifBlank { user.username.ifBlank { "Creator" } }
                val handle = user.username.ifBlank { "user" }
                FeedCreatorPreviewUi(
                    userId = user.userId,
                    displayName = displayName,
                    handle = handle,
                    avatarBase64 = user.avatarBase64,
                    isFollowing = user.userId in followedUserIds
                )
            }
        FeedCreatorsStripUi(creators = creators)
    }

    val savedPostIds = remember(savedPosts) {
        savedPosts.map { it.postId }.toSet()
    }

    val reportedPostIds = remember(userReports) {
        userReports.map { it.postId }.toSet()
    }

    val incomingRequests = remember(collaborationRequests, profile.userId) {
        collaborationRequests.filter { it.toUserId == profile.userId }
    }
    val pendingIncomingCount = remember(incomingRequests) {
        incomingRequests.count { it.status == "PENDING" }
    }
    val acceptedCollabsByPostId = remember(collaborationRequests) {
        collaborationRequests
            .filter { it.status == "ACCEPTED" }
            .groupBy { it.postId }
    }

    val allRealPostsById = remember(postsState) {
        (postsState as? UiState.Success)?.data.orEmpty().associateBy { it.id }
    }
    val totalFeedCount = allRealPostsById.size
    val followingFeedCount = remember(postsState, followedUserIds) {
        val list = (postsState as? UiState.Success)?.data.orEmpty()
        list.count { it.userId in followedUserIds }
    }

    // Single stable callback holder prevents allocating 9 new inline lambdas per card on every recomposition
    val context = LocalContext.current
    val latestPostsById by rememberUpdatedState(allRealPostsById)
    val latestUsersById by rememberUpdatedState(usersById)
    val latestOnOpenUserProfile by rememberUpdatedState(onOpenUserProfile)
    val latestOnToggleFollow by rememberUpdatedState(onToggleFollow)
    val latestOnToggleLike by rememberUpdatedState(onToggleLike)
    val latestOnToggleSave by rememberUpdatedState(onToggleSave)
    val latestOnDeletePost by rememberUpdatedState(onDeletePost)

    val feedCardActions = remember(context) {
        FeedCardActions(
            onOpenUserProfile = { userId -> latestOnOpenUserProfile(userId) },
            onToggleFollow = { userId -> latestOnToggleFollow(userId) },
            onToggleLike = { postId -> latestPostsById[postId]?.let { latestOnToggleLike(it) } },
            onToggleSave = { postId -> latestPostsById[postId]?.let { latestOnToggleSave(it) } },
            onReportPost = { postId -> activeReportPostId = postId },
            onOpenComments = { postId -> activeCommentPostId = postId },
            onOpenPostDetail = { postId -> activeViewerPostId = postId },
            onDeletePost = { postId -> latestPostsById[postId]?.let { latestOnDeletePost(it) } },
            onSharePost = { postId ->
                val post = latestPostsById[postId] ?: return@FeedCardActions
                val liveAuthor = latestUsersById[post.userId]
                val authorUsername = (liveAuthor?.username?.ifBlank { post.authorUsername } ?: post.authorUsername)
                    .ifBlank { "user" }
                PostDeepLinkHelper.sharePostDeepLink(
                    context = context,
                    post = post,
                    authorUsername = authorUsername,
                    normalizedHashtags = LuminaRepository.parseHashtagList(post.hashtags)
                )
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val notificationBadgeTotal = unreadNotificationsCount + pendingIncomingCount
            HomeTopHeaderBar(
                selectedTab = selectedTopTab,
                isMasonryGridMode = isMasonryGridMode,
                feedCount = totalFeedCount,
                followingCount = followingFeedCount,
                pendingRequestsCount = notificationBadgeTotal,
                onSelectTab = { selectedTopTab = it },
                onToggleLayoutMode = { isMasonryGridMode = !isMasonryGridMode },
                onOpenRequests = onOpenNotifications,
                onOpenUpload = onNavigateUpload,
                onOpenSearch = onNavigateSearch
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1040.dp)
            ) {
                val gridColumns = remember(maxWidth) {
                    when {
                        maxWidth >= 900.dp -> 4
                        maxWidth >= 600.dp -> 3
                        else -> 2
                    }
                }

                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefreshFeed()
                    },
                    state = pullToRefreshState,
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pullToRefreshState,
                            isRefreshing = isRefreshing,
                            containerColor = colorScheme.surfaceContainerHigh,
                            color = colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .testTag("home_feed_refresh_indicator")
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home_feed_pull_to_refresh")
                ) {
                    when (postsState) {
                        is UiState.Loading -> {
                            MasonryFeedLoadingGrid(columns = gridColumns)
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = postsState.message,
                                    color = colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.size(16.dp))
                                Button(
                                    onClick = onRefreshFeed,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colorScheme.primary,
                                        contentColor = colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("home_feed_error_retry_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Refresh Feed",
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        is UiState.Success -> {
                            val allRealPosts = postsState.data
                            val displayedPosts = remember(allRealPosts, selectedTopTab, followedUserIds) {
                                when (selectedTopTab) {
                                    HomeTopTab.FEED -> allRealPosts
                                    HomeTopTab.FOLLOWING -> allRealPosts.filter { it.userId in followedUserIds }
                                }
                            }

                            if (displayedPosts.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(top = 12.dp, bottom = 96.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    HomeStoriesTray(
                                        currentProfile = profile,
                                        storyGroups = storyGroups,
                                        onAddStory = { showCreateStorySheet = true },
                                        onOpenStoryGroup = { idx -> activeStoryGroupIndex = idx },
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )

                                    Spacer(modifier = Modifier.size(12.dp))

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 520.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        NoPostsAvailableEmptyState(
                                            title = "No posts yet",
                                            subtitle = if (selectedTopTab == HomeTopTab.FEED) {
                                                "Share your first photo to get started."
                                            } else if (followedUserIds.isEmpty()) {
                                                "Follow people to see their posts here."
                                            } else {
                                                "No posts from people you follow yet."
                                            },
                                            icon = if (selectedTopTab == HomeTopTab.FEED) {
                                                Icons.Rounded.PhotoLibrary
                                            } else {
                                                Icons.Rounded.PeopleOutline
                                            },
                                            primaryButtonText = if (selectedTopTab == HomeTopTab.FEED) {
                                                "Create Post"
                                            } else {
                                                "Find People"
                                            },
                                            onPrimaryClick = {
                                                if (selectedTopTab == HomeTopTab.FEED) {
                                                    onNavigateUpload()
                                                } else {
                                                    onNavigateSearch()
                                                }
                                            },
                                            secondaryButtonText = if (selectedTopTab == HomeTopTab.FOLLOWING && allRealPosts.isNotEmpty()) {
                                                "View Feed"
                                            } else {
                                                null
                                            },
                                            onSecondaryClick = if (selectedTopTab == HomeTopTab.FOLLOWING && allRealPosts.isNotEmpty()) {
                                                { selectedTopTab = HomeTopTab.FEED }
                                            } else {
                                                null
                                            }
                                        )
                                    }
                                }
                            } else {
                                val gridSpans = remember(displayedPosts, gridColumns, isMasonryGridMode) {
                                    computeMasonryGridSpans(
                                        posts = displayedPosts,
                                        columns = gridColumns,
                                        masonryEnabled = isMasonryGridMode
                                    )
                                }

                                // Pre-project into @Immutable UI models so each LazyVerticalGrid card is 100% skippable
                                val feedUiModels = remember(
                                    displayedPosts,
                                    gridSpans,
                                    usersById,
                                    usersByUsername,
                                    likesCountByPostId,
                                    likedPostIdsByMe,
                                    commentsByPostId,
                                    acceptedCollabsByPostId,
                                    followedUserIds,
                                    savedPostIds,
                                    reportedPostIds,
                                    profile.userId
                                ) {
                                    displayedPosts.mapIndexed { index, post ->
                                        val liveAuthor = usersById[post.userId]
                                        val authorUsername = (liveAuthor?.username?.ifBlank { post.authorUsername }
                                            ?: post.authorUsername).ifBlank { "user" }
                                        val authorDisplayName = (liveAuthor?.displayName?.ifBlank { post.authorDisplayName }
                                            ?: post.authorDisplayName).ifBlank { authorUsername }
                                        val authorAvatar = if (!liveAuthor?.avatarBase64.isNullOrBlank()) {
                                            liveAuthor?.avatarBase64.orEmpty()
                                        } else {
                                            post.authorAvatarBase64
                                        }
                                        val acceptedCollabs = acceptedCollabsByPostId[post.id].orEmpty().map { collab ->
                                            FeedCollaboratorUi(
                                                toUserId = collab.toUserId,
                                                toUsername = collab.toUsername,
                                                requestType = collab.requestType
                                            )
                                        }
                                        val firstCollab = acceptedCollabs.firstOrNull { it.requestType == "COLLABORATION" }
                                        val headerTitle = if (firstCollab != null) {
                                            "$authorUsername & ${firstCollab.toUsername}"
                                        } else {
                                            authorDisplayName
                                        }
                                        val acceptedHandles = acceptedCollabs.map { it.toUsername.lowercase() }.toSet()
                                        val taggedUsers = post.taggedUsernames
                                            .split(",")
                                            .map { it.trim().removePrefix("@") }
                                            .filter { it.isNotBlank() && it.lowercase() !in acceptedHandles }
                                            .map { handle ->
                                                FeedTaggedUserUi(
                                                    handle = handle,
                                                    resolvedUserId = usersByUsername[handle.lowercase()]?.userId
                                                )
                                            }
                                        val postComments = commentsByPostId[post.id].orEmpty()
                                        val recentComments = postComments.takeLast(2).map { comment ->
                                            val liveCommenter = usersById[comment.userId]
                                            val handle = (liveCommenter?.username?.ifBlank { comment.authorUsername }
                                                ?: comment.authorUsername).ifBlank { "user" }
                                            FeedCommentPreviewUi(
                                                id = comment.id,
                                                commenterHandle = handle,
                                                text = comment.text
                                            )
                                        }
                                        FeedPostUiModel(
                                            postId = post.id,
                                            userId = post.userId,
                                            displayImageSource = post.displayImageSource,
                                            caption = post.caption,
                                            locationTag = post.locationTag,
                                            aspectRatioLabel = post.aspectRatioLabel,
                                            commentsEnabled = post.commentsEnabled,
                                            elapsedTimeLabel = formatRelativeTimestamp(post.createdAt),
                                            authorUsername = authorUsername,
                                            authorDisplayName = authorDisplayName,
                                            authorAvatar = authorAvatar,
                                            headerTitle = headerTitle,
                                            isOwnPost = post.userId == profile.userId,
                                            isFollowingAuthor = post.userId in followedUserIds,
                                            likesCount = likesCountByPostId[post.id] ?: 0,
                                            isLikedByMe = post.id in likedPostIdsByMe,
                                            isSavedByMe = post.id in savedPostIds,
                                            isReportedByMe = post.id in reportedPostIds,
                                            commentsCount = postComments.size,
                                            tileIndex = index,
                                            span = gridSpans.getOrElse(index) { 1 },
                                            normalizedHashtags = LuminaRepository.parseHashtagList(post.hashtags),
                                            acceptedCollaborators = acceptedCollabs,
                                            taggedUsers = taggedUsers,
                                            recentComments = recentComments
                                        )
                                    }
                                }

                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(gridColumns),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("home_feed_lazy_grid"),
                                    contentPadding = PaddingValues(
                                        start = 14.dp,
                                        end = 14.dp,
                                        top = 12.dp,
                                        bottom = 118.dp
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    item(
                                        key = "home_stories_tray_item",
                                        span = { GridItemSpan(maxLineSpan) },
                                        contentType = "stories_tray"
                                    ) {
                                        HomeStoriesTray(
                                            currentProfile = profile,
                                            storyGroups = storyGroups,
                                            onAddStory = { showCreateStorySheet = true },
                                            onOpenStoryGroup = { idx -> activeStoryGroupIndex = idx }
                                        )
                                    }

                                    if (feedCreatorsStripUi.creators.isNotEmpty()) {
                                        item(
                                            key = "feed_creators_preview_strip",
                                            span = { GridItemSpan(maxLineSpan) },
                                            contentType = "creators_strip"
                                        ) {
                                            FeedCreatorsPreviewStrip(
                                                stripUi = feedCreatorsStripUi,
                                                onOpenUserProfile = feedCardActions.onOpenUserProfile,
                                                onToggleFollow = feedCardActions.onToggleFollow
                                            )
                                        }
                                    }

                                    items(
                                        items = feedUiModels,
                                        key = { it.postId },
                                        contentType = { model ->
                                            if (model.span >= gridColumns) "featured_post" else "compact_post"
                                        },
                                        span = { model ->
                                            GridItemSpan(model.span.coerceIn(1, maxLineSpan))
                                        }
                                    ) { model ->
                                        if (model.span >= gridColumns) {
                                            FeaturedMasonryPostCard(
                                                item = model,
                                                actions = feedCardActions
                                            )
                                        } else {
                                            CompactMasonryPostCard(
                                                item = model,
                                                actions = feedCardActions
                                            )
                                        }
                                    }
                                }
                            }
                        }
                }
            }
        }
    }
    }

    if (showRequestsDialog) {
        CollaborationRequestsDialog(
            incomingRequests = incomingRequests,
            onAccept = { req -> onRespondCollabRequest(req, true) },
            onDecline = { req -> onRespondCollabRequest(req, false) },
            onOpenUserProfile = onOpenUserProfile,
            onDismiss = { showRequestsDialog = false }
        )
    }

    val activePostForViewer = remember(activeViewerPostId, postsState) {
        val list = (postsState as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == activeViewerPostId }
    }

    if (activePostForViewer != null) {
        val viewerLikesCount = remember(allLikes, activePostForViewer.id) {
            allLikes.count { it.postId == activePostForViewer.id }
        }
        val viewerLikedByMe = remember(allLikes, activePostForViewer.id, profile.userId) {
            allLikes.any { it.postId == activePostForViewer.id && it.userId == profile.userId }
        }
        val viewerSavedByMe = activePostForViewer.id in savedPostIds
        val viewerReportedByMe = activePostForViewer.id in reportedPostIds
        val viewerCommentsCount = remember(allComments, activePostForViewer.id) {
            allComments.count { it.postId == activePostForViewer.id }
        }
        PostViewerModal(
            post = activePostForViewer,
            liveAuthor = usersById[activePostForViewer.userId],
            isOwnPost = activePostForViewer.userId == profile.userId,
            isFollowingAuthor = activePostForViewer.userId in followedUserIds,
            likesCount = viewerLikesCount,
            isLikedByMe = viewerLikedByMe,
            isSavedByMe = viewerSavedByMe,
            isReportedByMe = viewerReportedByMe,
            commentsCount = viewerCommentsCount,
            onDismiss = { activeViewerPostId = null },
            onAuthorClick = {
                val targetUserId = activePostForViewer.userId
                activeViewerPostId = null
                onOpenUserProfile(targetUserId)
            },
            onToggleFollowAuthor = { onToggleFollow(activePostForViewer.userId) },
            onToggleLike = { onToggleLike(activePostForViewer) },
            onToggleSave = { onToggleSave(activePostForViewer) },
            onReportClick = { activeReportPostId = activePostForViewer.id },
            onOpenComments = {
                activeCommentPostId = activePostForViewer.id
            },
            onDelete = {
                onDeletePost(activePostForViewer)
                activeViewerPostId = null
            }
        )
    }

    val activePostForComments = remember(activeCommentPostId, postsState) {
        val list = (postsState as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == activeCommentPostId }
    }

    if (activePostForComments != null) {
        val postCommentsFlow = remember(activePostForComments.id) {
            observePostComments(activePostForComments.id)
        }
        val subCollectionCommentsState by postCommentsFlow.collectAsState(initial = UiState.Loading)
        val fallbackComments = remember(allComments, activePostForComments.id) {
            allComments.filter { it.postId == activePostForComments.id }
        }
        PostCommentsBottomSheet(
            post = activePostForComments,
            commentsState = subCollectionCommentsState,
            legacyComments = fallbackComments,
            currentUserProfile = profile,
            usersById = usersById,
            currentUserId = profile.userId,
            onDismiss = { activeCommentPostId = null },
            onAddComment = { text -> onAddComment(activePostForComments, text) },
            onDeleteComment = onDeleteComment,
            onOpenUserProfile = { userId ->
                activeCommentPostId = null
                activeViewerPostId = null
                onOpenUserProfile(userId)
            }
        )
    }

    val activePostForReport = remember(activeReportPostId, postsState) {
        val list = (postsState as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == activeReportPostId }
    }

    if (activePostForReport != null) {
        ReportPostDialog(
            post = activePostForReport,
            alreadyReported = activePostForReport.id in reportedPostIds,
            onDismiss = { activeReportPostId = null },
            onSubmitReport = { reason, details ->
                onReportPost(activePostForReport, reason, details)
                activeReportPostId = null
            }
        )
    }

    if (showCreateStorySheet) {
        CreateStorySheet(
            isSaving = isSavingStory,
            onDismiss = { showCreateStorySheet = false },
            onPublishStory = { jpegBytes, fallbackBase64, caption, locationTag ->
                onPublishStory(jpegBytes, fallbackBase64, caption, locationTag) {
                    showCreateStorySheet = false
                }
            }
        )
    }

    val openStoryIdx = activeStoryGroupIndex
    if (openStoryIdx != null && storyGroups.isNotEmpty()) {
        StoryViewerDialog(
            storyGroups = storyGroups,
            initialGroupIndex = openStoryIdx.coerceIn(0, storyGroups.lastIndex),
            currentProfile = profile,
            onDismiss = { activeStoryGroupIndex = null },
            onMarkStoryViewed = onMarkStoryViewed,
            onDeleteStory = onDeleteStory,
            onOpenUserProfile = { targetId ->
                activeStoryGroupIndex = null
                onOpenUserProfile(targetId)
            },
            observeStoryViews = observeStoryViews
        )
    }
}

@Composable
private fun HomeTopHeaderBar(
    selectedTab: HomeTopTab,
    isMasonryGridMode: Boolean,
    feedCount: Int,
    followingCount: Int,
    pendingRequestsCount: Int,
    onSelectTab: (HomeTopTab) -> Unit,
    onToggleLayoutMode: () -> Unit,
    onOpenRequests: () -> Unit,
    onOpenUpload: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1040.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Brand on Left, Action Circles on Right (Never wraps!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LuminaBrandLogo(size = 30.dp)
                    Text(
                        text = "Lumina",
                        color = colorScheme.onSurface,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassCircleIconButton(
                        icon = if (isMasonryGridMode) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                        contentDescription = if (isMasonryGridMode) "Switch to Full-Width Cards" else "Switch to Masonry Grid",
                        onClick = onToggleLayoutMode,
                        size = 38.dp,
                        modifier = Modifier.testTag("home_layout_toggle_button")
                    )
                    GlassCircleIconButton(
                        icon = Icons.Rounded.NotificationsNone,
                        contentDescription = "Notifications",
                        onClick = onOpenRequests,
                        size = 38.dp,
                        badgeCount = pendingRequestsCount,
                        modifier = Modifier.testTag("home_notifications_button")
                    )
                    GlassCircleIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Create Post",
                        onClick = onOpenUpload,
                        size = 38.dp,
                        modifier = Modifier.testTag("home_top_upload_button")
                    )
                    GlassCircleIconButton(
                        icon = Icons.Rounded.Search,
                        contentDescription = "Search Users",
                        onClick = onOpenSearch,
                        size = 38.dp,
                        modifier = Modifier.testTag("home_search_button")
                    )
                }
            }

            // Row 2: Clean Segmented Pill Tabs (Feed | Following) with full breathing room
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HomeTopTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val countBadge = if (tab == HomeTopTab.FEED) feedCount else followingCount
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) colorScheme.surface else Color.Transparent,
                        shadowElevation = if (isSelected) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTab(tab) }
                            .testTag("home_top_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tab.title,
                                color = if (isSelected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (countBadge > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isSelected) {
                                        colorScheme.primary.copy(alpha = 0.14f)
                                    } else {
                                        colorScheme.outline.copy(alpha = 0.4f)
                                    }
                                ) {
                                    Text(
                                        text = formatCompactCount(countBadge),
                                        color = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.5f), thickness = 0.6.dp)
}

@Composable
fun PostHeartLikeButton(
    postId: String,
    isLiked: Boolean,
    likesCount: Int,
    iconScale: Float = 1.0f,
    compact: Boolean = false,
    onToggleLike: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    val heartPopScale = remember(postId) { Animatable(1.0f) }
    val burstProgress = remember(postId) { Animatable(0f) }
    var previousLiked by remember(postId) { mutableStateOf(isLiked) }

    LaunchedEffect(isLiked) {
        if (isLiked != previousLiked) {
            previousLiked = isLiked
            if (isLiked) {
                launch {
                    heartPopScale.snapTo(0.76f)
                    heartPopScale.animateTo(
                        targetValue = 1.38f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                    heartPopScale.animateTo(
                        targetValue = 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    )
                }
                launch {
                    burstProgress.snapTo(0f)
                    burstProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                    )
                }
            } else {
                launch {
                    burstProgress.snapTo(0f)
                    heartPopScale.snapTo(0.84f)
                    heartPopScale.animateTo(
                        targetValue = 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
            }
        }
    }

    val containerBg by animateColorAsState(
        targetValue = if (isLiked) LuminaRedBadge.copy(alpha = 0.14f) else colorScheme.surfaceVariant,
        animationSpec = tween(durationMillis = 220),
        label = "heartPillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isLiked) LuminaRedBadge.copy(alpha = 0.42f) else Color.Transparent,
        animationSpec = tween(durationMillis = 220),
        label = "heartPillBorder"
    )
    val contentTint by animateColorAsState(
        targetValue = if (isLiked) LuminaRedBadge else colorScheme.onSurface,
        animationSpec = tween(durationMillis = 200),
        label = "heartTint"
    )

    val iconSize = if (compact) 16.dp else 19.dp
    val boxSize = if (compact) 22.dp else 26.dp
    val horizPadding = if (compact) 9.dp else 12.dp
    val vertPadding = if (compact) 5.dp else 7.dp
    val textSize = if (compact) 11.5.sp else 13.sp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(containerBg)
            .border(width = 0.8.dp, color = borderColor, shape = RoundedCornerShape(50))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleLike()
            }
            .padding(horizontal = horizPadding, vertical = vertPadding)
            .testTag("like_button_$postId")
    ) {
        Box(
            modifier = Modifier.size(boxSize),
            contentAlignment = Alignment.Center
        ) {
            val burst = burstProgress.value
            if (burst in 0.01f..0.99f) {
                Canvas(modifier = Modifier.size(boxSize)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = size.minDimension * 0.56f
                    val alpha = (1f - burst).coerceIn(0f, 1f)

                    // Expanding halo ring
                    drawCircle(
                        color = LuminaRedBadge.copy(alpha = alpha * 0.55f),
                        radius = maxRadius * (0.45f + 0.55f * burst),
                        center = center,
                        style = Stroke(width = (2.2f * alpha).coerceAtLeast(0.6f))
                    )

                    // 6 crisp radial sparkle dots
                    val dotCount = 6
                    val dotDistance = maxRadius * (0.42f + 0.62f * burst)
                    val dotRadius = (2.4f * alpha).coerceAtLeast(0.7f)
                    for (i in 0 until dotCount) {
                        val angle = (2.0 * PI * i / dotCount) - (PI / 6.0)
                        val dx = center.x + (cos(angle) * dotDistance).toFloat()
                        val dy = center.y + (sin(angle) * dotDistance).toFloat()
                        drawCircle(
                            color = LuminaRedBadge.copy(alpha = alpha * 0.9f),
                            radius = dotRadius,
                            center = Offset(dx, dy)
                        )
                    }
                }
            }

            Icon(
                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isLiked) "Unlike" else "Like",
                tint = contentTint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        val s = heartPopScale.value * iconScale
                        scaleX = s
                        scaleY = s
                    }
            )
        }
        Spacer(modifier = Modifier.width(if (compact) 3.dp else 4.dp))
        AnimatedContent(
            targetState = likesCount,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInVertically { it / 2 } + fadeIn(tween(180))) togetherWith
                        (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
                } else {
                    (slideInVertically { -it / 2 } + fadeIn(tween(180))) togetherWith
                        (slideOutVertically { it / 2 } + fadeOut(tween(140)))
                }
            },
            label = "likeCounterRoll"
        ) { animatedCount ->
            Text(
                text = formatCompactCount(animatedCount),
                color = contentTint,
                fontSize = textSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun PostBookmarkButton(
    postId: String,
    isSaved: Boolean,
    iconScale: Float = 1.0f,
    showLabel: Boolean = false,
    onToggleSave: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (isSaved) colorScheme.primary.copy(alpha = 0.14f) else colorScheme.surfaceVariant
            )
            .border(
                width = 0.8.dp,
                color = if (isSaved) colorScheme.primary.copy(alpha = 0.5f) else colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onToggleSave)
            .padding(horizontal = if (showLabel) 12.dp else 9.dp, vertical = 7.dp)
            .testTag("save_post_button_$postId")
    ) {
        Icon(
            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
            contentDescription = if (isSaved) "Remove from Saved" else "Save Post",
            tint = if (isSaved) colorScheme.primary else colorScheme.onSurface,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
        if (showLabel) {
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = if (isSaved) "Saved" else "Save",
                color = if (isSaved) colorScheme.primary else colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
