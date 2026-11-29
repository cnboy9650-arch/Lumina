package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.CollaborationRequest
import com.example.data.FollowRelation
import com.example.data.ImageUtils
import com.example.data.LocationHelper
import com.example.data.LuminaAspectRatio
import com.example.data.LuminaRepository
import com.example.data.Post
import com.example.data.PostComment
import com.example.data.PostLike
import com.example.data.PostReport
import com.example.data.SavedPost
import com.example.data.Story
import com.example.data.StoryHighlight
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.theme.LuminaBlue
import com.example.ui.theme.LuminaCyan
import com.example.ui.theme.LuminaRedBadge
import kotlinx.coroutines.launch

enum class ProfileGridTab {
    POSTS,
    SAVED
}

@Composable
fun ProfileScreen(
    loggedInProfile: UserProfile,
    targetProfile: UserProfile,
    postsState: UiState<List<Post>>,
    allLikes: List<PostLike>,
    savedPosts: List<SavedPost> = emptyList(),
    userReports: List<PostReport> = emptyList(),
    allComments: List<PostComment>,
    allFollows: List<FollowRelation>,
    registeredUsers: List<UserProfile>,
    collaborationRequests: List<CollaborationRequest> = emptyList(),
    activeStories: List<Story> = emptyList(),
    viewedStoryIds: Set<String> = emptySet(),
    viewModel: LuminaViewModel,
    onOpenEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleLike: (Post) -> Unit,
    onToggleSave: (Post) -> Unit = {},
    onReportPost: (Post, String, String) -> Unit = { _, _, _ -> },
    onAddComment: (Post, String) -> Unit,
    onDeleteComment: (PostComment) -> Unit,
    onDeletePost: (Post) -> Unit,
    onToggleFollow: (String) -> Unit,
    onMessageUser: (UserProfile) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOwnProfile = loggedInProfile.userId == targetProfile.userId

    var selectedPostIdForViewer by remember { mutableStateOf<String?>(null) }
    var selectedPostIdForComments by remember { mutableStateOf<String?>(null) }
    var selectedPostIdForReport by remember { mutableStateOf<String?>(null) }
    var activeHighlightIdForViewer by remember { mutableStateOf<String?>(null) }
    var showHighlightEditor by remember { mutableStateOf(false) }
    var editingHighlight by remember { mutableStateOf<StoryHighlight?>(null) }
    var showCreateStorySheet by remember { mutableStateOf(false) }
    var showTargetStoryViewer by remember { mutableStateOf(false) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showAvatarSourceDialog by remember { mutableStateOf(false) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    val isSaving by viewModel.isSaving.collectAsState()

    val quickAvatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageUtils.loadBitmapFromUri(context, uri, maxDimension = 1280)
                if (bmp != null) {
                    pendingCropBitmap = bmp
                }
            }
        }
    }

    val quickAvatarCamera = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = cameraTempUri
        if (success && capturedUri != null) {
            scope.launch {
                val bmp = ImageUtils.loadBitmapFromUri(context, capturedUri, maxDimension = 1280)
                if (bmp != null) {
                    pendingCropBitmap = bmp
                }
            }
        }
    }

    val userPostsFlow = remember(targetProfile.userId, viewModel) {
        viewModel.observeUserPosts(targetProfile.userId)
    }
    val userPostsFromQueryState by userPostsFlow.collectAsState(initial = UiState.Loading)

    val userHighlightsFlow = remember(targetProfile.userId, viewModel) {
        viewModel.observeUserHighlights(targetProfile.userId)
    }
    val userHighlightsState by userHighlightsFlow.collectAsState(initial = UiState.Loading)
    val storyHighlights = (userHighlightsState as? UiState.Success)?.data.orEmpty()

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()

    // Include posts authored by targetProfile AND posts where targetProfile accepted a COLLABORATION request
    val acceptedCollabPostIds = remember(collaborationRequests, targetProfile.userId) {
        collaborationRequests
            .filter {
                it.toUserId == targetProfile.userId &&
                    it.requestType == "COLLABORATION" &&
                    it.status == "ACCEPTED"
            }
            .map { it.postId }
            .toSet()
    }

    val userPosts = remember(userPostsFromQueryState, allPosts, targetProfile.userId, acceptedCollabPostIds) {
        val ownQueried = (userPostsFromQueryState as? UiState.Success)?.data
            ?: allPosts.filter { it.userId == targetProfile.userId }
        val collabPosts = allPosts.filter { it.id in acceptedCollabPostIds && it.userId != targetProfile.userId }
        (ownQueried + collabPosts)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    val followersCount = remember(allFollows, targetProfile.userId) {
        allFollows.count { it.followingId == targetProfile.userId }
    }
    val followingCount = remember(allFollows, targetProfile.userId) {
        allFollows.count { it.followerId == targetProfile.userId }
    }
    val isFollowingTarget = remember(allFollows, loggedInProfile.userId, targetProfile.userId) {
        allFollows.any { it.followerId == loggedInProfile.userId && it.followingId == targetProfile.userId }
    }

    val totalUserLikesCount = remember(userPosts, allLikes) {
        val userPostIds = userPosts.map { it.id }.toSet()
        allLikes.count { it.postId in userPostIds }
    }

    val usersById = remember(registeredUsers) {
        registeredUsers.associateBy { it.userId }
    }

    val savedPostIds = remember(savedPosts) {
        savedPosts.map { it.postId }.toSet()
    }

    val reportedPostIds = remember(userReports) {
        userReports.map { it.postId }.toSet()
    }

    val bookmarkedPosts = remember(savedPosts, allPosts, isOwnProfile) {
        if (!isOwnProfile) {
            emptyList()
        } else {
            val postsById = allPosts.associateBy { it.id }
            savedPosts.mapNotNull { saved -> postsById[saved.postId] }
        }
    }

    val postsById = remember(allPosts, userPosts) {
        buildMap<String, Post> {
            allPosts.forEach { put(it.id, it) }
            userPosts.forEach { put(it.id, it) }
        }
    }

    val targetStoryGroup = remember(activeStories, usersById, loggedInProfile.userId, viewedStoryIds, targetProfile.userId) {
        groupActiveStoriesByAuthor(
            stories = activeStories,
            usersById = usersById,
            currentUserId = loggedInProfile.userId,
            viewedStoryIds = viewedStoryIds
        ).firstOrNull { it.userId == targetProfile.userId }
    }

    UserProfileComponent(
        loggedInUserId = loggedInProfile.userId,
        targetProfile = targetProfile,
        isOwnProfile = isOwnProfile,
        userPosts = userPosts,
        storyHighlights = storyHighlights,
        postsById = postsById,
        acceptedCollabPostIds = acceptedCollabPostIds,
        savedPostsList = bookmarkedPosts,
        savedPostIds = savedPostIds,
        allLikes = allLikes,
        followersCount = followersCount,
        followingCount = followingCount,
        totalLikesReceived = totalUserLikesCount,
        isFollowingTarget = isFollowingTarget,
        hasActiveStory = targetStoryGroup != null,
        hasUnseenStory = targetStoryGroup?.hasUnseen == true,
        onBack = onBack,
        onOpenSettings = onOpenSettings,
        onOpenEditProfile = onOpenEditProfile,
        onPickAvatar = { showAvatarSourceDialog = true },
        onAddStory = { showCreateStorySheet = true },
        onViewStory = {
            if (targetStoryGroup != null) {
                showTargetStoryViewer = true
            }
        },
        onToggleFollow = { onToggleFollow(targetProfile.userId) },
        onMessageUser = { onMessageUser(targetProfile) },
        onSelectPost = { post -> selectedPostIdForViewer = post.id },
        onAddHighlight = {
            editingHighlight = null
            showHighlightEditor = true
        },
        onOpenHighlight = { highlight ->
            activeHighlightIdForViewer = highlight.id
        },
        onEditHighlight = { highlight ->
            editingHighlight = highlight
            showHighlightEditor = true
        }
    )

    if (showAvatarSourceDialog && isOwnProfile) {
        AlertDialog(
            onDismissRequest = { showAvatarSourceDialog = false },
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Update Profile Photo",
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showAvatarSourceDialog = false
                            val uri = ImageUtils.createCameraTempUri(context)
                            if (uri != null) {
                                cameraTempUri = uri
                                quickAvatarCamera.launch(uri)
                            } else {
                                viewModel.showBanner("Could not open camera.")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("profile_avatar_camera_option")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Take Photo", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }

                    OutlinedButton(
                        onClick = {
                            showAvatarSourceDialog = false
                            quickAvatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("profile_avatar_gallery_option")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choose Photo", color = colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAvatarSourceDialog = false }) {
                    Text("Cancel", color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Interactive 1:1 Profile Picture Crop Dialog when user picks/captures a photo
    val cropBmp = pendingCropBitmap
    if (cropBmp != null) {
        ProfilePictureCropDialog(
            sourceBitmap = cropBmp,
            onDismiss = { pendingCropBitmap = null },
            onSaveCroppedBase64 = { croppedBase64 ->
                pendingCropBitmap = null
                viewModel.saveEditedProfile(
                    currentProfile = loggedInProfile,
                    newDisplayName = loggedInProfile.displayName,
                    newUsername = loggedInProfile.username,
                    newBio = loggedInProfile.bio,
                    newAvatarBase64 = croppedBase64,
                    onComplete = {}
                )
            }
        )
    }

    val activePost = remember(selectedPostIdForViewer, userPosts, allPosts) {
        userPosts.firstOrNull { it.id == selectedPostIdForViewer }
            ?: allPosts.firstOrNull { it.id == selectedPostIdForViewer }
    }
    if (activePost != null) {
        val postLikesCount = allLikes.count { it.postId == activePost.id }
        val isLikedByMe = allLikes.any { it.postId == activePost.id && it.userId == loggedInProfile.userId }
        val isSavedByMe = activePost.id in savedPostIds
        val isReportedByMe = activePost.id in reportedPostIds
        val postCommentsCount = allComments.count { it.postId == activePost.id }

        PostViewerModal(
            post = activePost,
            liveAuthor = usersById[activePost.userId],
            isOwnPost = activePost.userId == loggedInProfile.userId,
            likesCount = postLikesCount,
            isLikedByMe = isLikedByMe,
            isSavedByMe = isSavedByMe,
            isReportedByMe = isReportedByMe,
            commentsCount = postCommentsCount,
            onDismiss = { selectedPostIdForViewer = null },
            onAuthorClick = {
                val targetUserId = activePost.userId
                selectedPostIdForViewer = null
                onOpenUserProfile(targetUserId)
            },
            onToggleLike = { onToggleLike(activePost) },
            onToggleSave = { onToggleSave(activePost) },
            onReportClick = { selectedPostIdForReport = activePost.id },
            onOpenComments = { selectedPostIdForComments = activePost.id },
            onDelete = {
                onDeletePost(activePost)
                selectedPostIdForViewer = null
            }
        )
    }

    val commentModalPost = remember(selectedPostIdForComments, userPosts, allPosts) {
        userPosts.firstOrNull { it.id == selectedPostIdForComments }
            ?: allPosts.firstOrNull { it.id == selectedPostIdForComments }
    }
    if (commentModalPost != null) {
        val postCommentsFlow = remember(commentModalPost.id) {
            viewModel.observePostComments(commentModalPost.id)
        }
        val subCollectionCommentsState by postCommentsFlow.collectAsState(initial = UiState.Loading)
        val fallbackComments = remember(allComments, commentModalPost.id) {
            allComments.filter { it.postId == commentModalPost.id }
        }
        PostCommentsBottomSheet(
            post = commentModalPost,
            commentsState = subCollectionCommentsState,
            legacyComments = fallbackComments,
            currentUserProfile = loggedInProfile,
            usersById = usersById,
            currentUserId = loggedInProfile.userId,
            onDismiss = { selectedPostIdForComments = null },
            onAddComment = { text -> onAddComment(commentModalPost, text) },
            onDeleteComment = onDeleteComment,
            onOpenUserProfile = { userId ->
                selectedPostIdForComments = null
                selectedPostIdForViewer = null
                onOpenUserProfile(userId)
            }
        )
    }

    val reportModalPost = remember(selectedPostIdForReport, userPosts, allPosts) {
        userPosts.firstOrNull { it.id == selectedPostIdForReport }
            ?: allPosts.firstOrNull { it.id == selectedPostIdForReport }
    }
    if (reportModalPost != null) {
        ReportPostDialog(
            post = reportModalPost,
            alreadyReported = reportModalPost.id in reportedPostIds,
            onDismiss = { selectedPostIdForReport = null },
            onSubmitReport = { reason, details ->
                onReportPost(reportModalPost, reason, details)
                selectedPostIdForReport = null
            }
        )
    }

    val activeHighlight = remember(activeHighlightIdForViewer, storyHighlights) {
        storyHighlights.firstOrNull { it.id == activeHighlightIdForViewer }
    }
    if (activeHighlight != null) {
        val resolvedHighlightPosts = remember(activeHighlight, postsById) {
            activeHighlight.postIds.mapNotNull { postsById[it] }
        }
        StoryHighlightViewerDialog(
            highlight = activeHighlight,
            resolvedPosts = resolvedHighlightPosts,
            ownerProfile = targetProfile,
            isOwnProfile = isOwnProfile,
            onDismiss = { activeHighlightIdForViewer = null },
            onOpenPost = { post ->
                activeHighlightIdForViewer = null
                selectedPostIdForViewer = post.id
            },
            onEdit = {
                editingHighlight = activeHighlight
                activeHighlightIdForViewer = null
                showHighlightEditor = true
            },
            onDelete = {
                val targetId = activeHighlight.id
                activeHighlightIdForViewer = null
                viewModel.deleteStoryHighlight(targetId)
            }
        )
    }

    if (showHighlightEditor && isOwnProfile) {
        StoryHighlightEditorSheet(
            existingHighlight = editingHighlight,
            availablePosts = userPosts,
            isSaving = isSaving,
            onDismiss = {
                showHighlightEditor = false
                editingHighlight = null
            },
            onSave = { title, selectedPosts, coverPost ->
                viewModel.saveStoryHighlight(
                    highlightId = editingHighlight?.id,
                    title = title,
                    selectedPosts = selectedPosts,
                    coverPost = coverPost,
                    onComplete = {
                        showHighlightEditor = false
                        editingHighlight = null
                    }
                )
            },
            onDelete = editingHighlight?.let { existing ->
                {
                    viewModel.deleteStoryHighlight(
                        highlightId = existing.id,
                        onComplete = {
                            showHighlightEditor = false
                            editingHighlight = null
                        }
                    )
                }
            }
        )
    }

    if (showCreateStorySheet && isOwnProfile) {
        CreateStorySheet(
            isSaving = isSaving,
            onDismiss = { showCreateStorySheet = false },
            onPublishStory = { imageJpegBytes, fallbackBase64, caption, locationTag ->
                viewModel.publishStory(
                    currentProfile = loggedInProfile,
                    imageJpegBytes = imageJpegBytes,
                    fallbackBase64 = fallbackBase64,
                    caption = caption,
                    locationTag = locationTag,
                    onComplete = { showCreateStorySheet = false }
                )
            }
        )
    }

    if (showTargetStoryViewer && targetStoryGroup != null) {
        StoryViewerDialog(
            storyGroups = listOf(targetStoryGroup),
            initialGroupIndex = 0,
            currentProfile = loggedInProfile,
            onDismiss = { showTargetStoryViewer = false },
            onMarkStoryViewed = { story -> viewModel.markStoryViewed(story, loggedInProfile) },
            onDeleteStory = { storyId -> viewModel.deleteStory(storyId) },
            onOpenUserProfile = { userId ->
                showTargetStoryViewer = false
                if (userId != targetProfile.userId) {
                    onOpenUserProfile(userId)
                }
            },
            observeStoryViews = { storyId -> viewModel.observeStoryViews(storyId) }
        )
    }
}

@Composable
fun UserProfileComponent(
    loggedInUserId: String,
    targetProfile: UserProfile,
    isOwnProfile: Boolean,
    userPosts: List<Post>,
    storyHighlights: List<StoryHighlight> = emptyList(),
    postsById: Map<String, Post> = emptyMap(),
    acceptedCollabPostIds: Set<String> = emptySet(),
    savedPostsList: List<Post> = emptyList(),
    savedPostIds: Set<String> = emptySet(),
    allLikes: List<PostLike>,
    followersCount: Int,
    followingCount: Int,
    totalLikesReceived: Int,
    isFollowingTarget: Boolean,
    hasActiveStory: Boolean = false,
    hasUnseenStory: Boolean = false,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onPickAvatar: () -> Unit,
    onAddStory: () -> Unit = {},
    onViewStory: () -> Unit = {},
    onToggleFollow: () -> Unit,
    onMessageUser: () -> Unit,
    onSelectPost: (Post) -> Unit,
    onAddHighlight: () -> Unit = {},
    onOpenHighlight: (StoryHighlight) -> Unit = {},
    onEditHighlight: (StoryHighlight) -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val displayUsername = targetProfile.username.ifBlank { "user" }
    val displayName = targetProfile.displayName.ifBlank { displayUsername }
    var selectedGridTab by remember(targetProfile.userId, isOwnProfile) {
        mutableStateOf(ProfileGridTab.POSTS)
    }
    val effectiveGridTab = if (isOwnProfile) selectedGridTab else ProfileGridTab.POSTS
    val displayedGridPosts = if (effectiveGridTab == ProfileGridTab.SAVED) {
        savedPostsList
    } else {
        userPosts
    }

    val likesCountByPostId = remember(allLikes) {
        allLikes.groupingBy { it.postId }.eachCount()
    }
    val likedPostIdsByMe = remember(allLikes, loggedInUserId) {
        allLikes.filter { it.userId == loggedInUserId }.map { it.postId }.toSet()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .testTag("user_profile_component"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .testTag("user_profile_posts_grid"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 116.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Artistic Modern Profile Header (Cover Art, Avatar + Story Ring, Bio, Stats, Actions)
            item(
                span = { GridItemSpan(3) },
                contentType = "profile_header"
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Artistic Cover Banner with Top Bar & Avatar Overlap
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .clip(RoundedCornerShape(24.dp))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_profile_cover_art),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.42f),
                                                Color.Black.copy(alpha = 0.16f),
                                                colorScheme.background.copy(alpha = 0.88f)
                                            )
                                        )
                                    )
                            )

                            // Top Bar overlaid on cover art
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (!isOwnProfile) {
                                        IconButton(
                                            onClick = onBack,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.36f))
                                                .testTag("profile_back_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Back",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.Black.copy(alpha = 0.36f)
                                    ) {
                                        Text(
                                            text = "@$displayUsername",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                if (isOwnProfile) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = onAddStory,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.36f))
                                                .testTag("profile_top_add_story_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Add Story",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = onOpenSettings,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.36f))
                                                .testTag("profile_settings_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Settings,
                                                contentDescription = "Settings",
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Profile Avatar with Active Story Ring overlapping bottom of cover banner
                        val storyRingBrush = remember(hasUnseenStory, colorScheme.outline) {
                            if (hasUnseenStory) {
                                Brush.sweepGradient(
                                    colors = listOf(LuminaBlue, LuminaCyan, Color(0xFF8B5CF6), LuminaBlue)
                                )
                            } else {
                                Brush.linearGradient(
                                    colors = listOf(colorScheme.outline, colorScheme.outlineVariant)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .padding(top = 78.dp)
                                .align(Alignment.TopCenter)
                                .size(106.dp)
                                .testTag("profile_avatar_box"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(104.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (hasActiveStory) {
                                            Modifier.border(3.dp, storyRingBrush, CircleShape)
                                        } else {
                                            Modifier.border(3.dp, colorScheme.background, CircleShape)
                                        }
                                    )
                                    .background(colorScheme.background)
                                    .clickable(
                                        enabled = hasActiveStory || isOwnProfile,
                                        onClick = {
                                            if (hasActiveStory) {
                                                onViewStory()
                                            } else if (isOwnProfile) {
                                                onPickAvatar()
                                            }
                                        }
                                    )
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                LuminaAvatar(
                                    avatarData = targetProfile.avatarBase64,
                                    displayName = displayName,
                                    size = 94.dp,
                                    showBorderRing = false
                                )
                            }

                            if (isOwnProfile) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.primary)
                                        .border(2.5.dp, colorScheme.background, CircleShape)
                                        .clickable(onClick = onPickAvatar)
                                        .testTag("profile_avatar_camera_badge"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = "Update Profile Picture",
                                        tint = colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Display Name & @username
                    Text(
                        text = displayName,
                        color = colorScheme.onBackground,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "@$displayUsername",
                            color = colorScheme.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasActiveStory) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = colorScheme.primary.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onViewStory)
                                    .testTag("profile_active_story_pill")
                            ) {
                                Text(
                                    text = "Story",
                                    color = colorScheme.primary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // User Bio Section
                    Spacer(modifier = Modifier.height(8.dp))
                    if (targetProfile.bio.isNotBlank()) {
                        Text(
                            text = targetProfile.bio,
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .testTag("profile_bio_text")
                        )
                    } else if (isOwnProfile) {
                        Text(
                            text = "Tap Edit Profile to add your bio.",
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .clickable(onClick = onOpenEditProfile)
                                .padding(horizontal = 20.dp, vertical = 2.dp)
                                .testTag("profile_bio_placeholder")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Stats Bar with crisp rounded icons: Posts | Followers | Following | Likes
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, colorScheme.outline.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileStatColumn(
                                icon = Icons.Rounded.GridView,
                                value = formatCompactCount(userPosts.size),
                                label = "Posts",
                                modifier = Modifier.weight(1f)
                            )
                            StatVerticalDivider()
                            ProfileStatColumn(
                                icon = Icons.Rounded.Group,
                                value = formatCompactCount(followersCount),
                                label = "Followers",
                                modifier = Modifier.weight(1f)
                            )
                            StatVerticalDivider()
                            ProfileStatColumn(
                                icon = Icons.Rounded.PersonAddAlt1,
                                value = formatCompactCount(followingCount),
                                label = "Following",
                                modifier = Modifier.weight(1f)
                            )
                            StatVerticalDivider()
                            ProfileStatColumn(
                                icon = Icons.Rounded.Favorite,
                                value = formatCompactCount(totalLikesReceived),
                                label = "Likes",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Action Buttons with crisp rounded icons
                    if (isOwnProfile) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenEditProfile,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("edit_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Edit Profile",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = onAddStory,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("profile_add_story_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Add Story",
                                    color = colorScheme.onBackground,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onToggleFollow,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isFollowingTarget) colorScheme.surfaceVariant else colorScheme.primary,
                                    contentColor = if (isFollowingTarget) colorScheme.onSurface else colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("follow_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isFollowingTarget) Icons.Rounded.Check else Icons.Rounded.PersonAddAlt1,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isFollowingTarget) "Following" else "Follow",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            OutlinedButton(
                                onClick = onMessageUser,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("profile_message_user_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Message",
                                    color = colorScheme.onBackground,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    ProfileStoryHighlightsRow(
                        highlights = storyHighlights,
                        postsById = postsById,
                        isOwnProfile = isOwnProfile,
                        onAddHighlight = onAddHighlight,
                        onOpenHighlight = onOpenHighlight,
                        onEditHighlight = onEditHighlight
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(10.dp))

                    // Grid Section Header OR Own Profile Tabs (Posts | Saved)
                    if (isOwnProfile) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colorScheme.surfaceVariant)
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(16.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isPostsSelected = effectiveGridTab == ProfileGridTab.POSTS
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isPostsSelected) colorScheme.surface else Color.Transparent,
                                shadowElevation = if (isPostsSelected) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedGridTab = ProfileGridTab.POSTS }
                                    .testTag("profile_tab_posts")
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GridView,
                                        contentDescription = null,
                                        tint = if (isPostsSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Posts (${userPosts.size})",
                                        color = if (isPostsSelected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        fontWeight = if (isPostsSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val isSavedSelected = effectiveGridTab == ProfileGridTab.SAVED
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSavedSelected) colorScheme.surface else Color.Transparent,
                                shadowElevation = if (isSavedSelected) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedGridTab = ProfileGridTab.SAVED }
                                    .testTag("profile_tab_saved")
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isSavedSelected) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = null,
                                        tint = if (isSavedSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Saved (${savedPostsList.size})",
                                        color = if (isSavedSelected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSavedSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (effectiveGridTab == ProfileGridTab.SAVED) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Only you can see what you've saved",
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GridView,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Posts",
                                    color = colorScheme.onBackground,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = "${userPosts.size} ${if (userPosts.size == 1) "post" else "posts"}",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            // Photo Grid or Clean Empty State
            if (displayedGridPosts.isEmpty()) {
                item(
                    span = { GridItemSpan(3) },
                    contentType = "profile_empty"
                ) {
                    if (effectiveGridTab == ProfileGridTab.SAVED) {
                        NoPostsAvailableEmptyState(
                            title = "No saved posts yet",
                            subtitle = "Bookmark posts from the Home Feed to save them to your private collection.",
                            icon = Icons.Rounded.BookmarkBorder
                        )
                    } else {
                        NoPostsAvailableEmptyState(
                            title = "No posts available",
                            subtitle = if (isOwnProfile) {
                                "Your photos and accepted collaborations will appear on your profile grid."
                            } else {
                                "@$displayUsername hasn't shared any photos yet."
                            },
                            icon = Icons.Rounded.PhotoLibrary
                        )
                    }
                }
            } else {
                items(
                    items = displayedGridPosts,
                    key = { "${effectiveGridTab.name}_${it.id}" },
                    contentType = { "profile_grid_tile" }
                ) { post ->
                    val postLikesCount = likesCountByPostId[post.id] ?: 0
                    val isLikedByMe = post.id in likedPostIdsByMe
                    val isSavedByMe = post.id in savedPostIds
                    val isCollabPost = post.id in acceptedCollabPostIds && post.userId != targetProfile.userId

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorScheme.surfaceVariant)
                            .clickable { onSelectPost(post) }
                            .testTag("profile_grid_photo_${post.id}")
                    ) {
                        LuminaPhotoImage(
                            imageData = post.displayImageSource,
                            contentDescription = post.caption.ifBlank { "Post by @${post.authorUsername.ifBlank { displayUsername }}" },
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        // Elapsed time badge
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.56f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(5.dp)
                        ) {
                            PostElapsedTimeText(
                                timestamp = post.createdAt,
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        // Collab or Saved top-end badge
                        if (isCollabPost) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = "Collaboration Post",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(11.dp)
                                )
                            }
                        } else if (isOwnProfile && isSavedByMe) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = "Saved",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(11.dp)
                                )
                            }
                        }

                        // Likes badge
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.58f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (isLikedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (isLikedByMe) LuminaRedBadge else Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = formatCompactCount(postLikesCount),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStatColumn(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.primary.copy(alpha = 0.85f),
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            color = colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatVerticalDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(32.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    )
}

@Composable
fun PostViewerModal(
    post: Post,
    liveAuthor: UserProfile? = null,
    isOwnPost: Boolean,
    isFollowingAuthor: Boolean = false,
    likesCount: Int,
    isLikedByMe: Boolean,
    isSavedByMe: Boolean = false,
    isReportedByMe: Boolean = false,
    commentsCount: Int,
    onDismiss: () -> Unit,
    onAuthorClick: (() -> Unit)? = null,
    onToggleFollowAuthor: (() -> Unit)? = null,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit = {},
    onReportClick: () -> Unit = {},
    onOpenComments: () -> Unit,
    onDelete: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val authorUsername = (liveAuthor?.username?.ifBlank { post.authorUsername } ?: post.authorUsername).ifBlank { "user" }
    val authorDisplayName = (liveAuthor?.displayName?.ifBlank { post.authorDisplayName } ?: post.authorDisplayName).ifBlank { authorUsername }
    val authorAvatar = if (!liveAuthor?.avatarBase64.isNullOrBlank()) {
        liveAuthor?.avatarBase64.orEmpty()
    } else {
        post.authorAvatarBase64
    }

    val aspectRatioFloat = LuminaAspectRatio.fromLabel(post.aspectRatioLabel).ratioFloat
    val normalizedHashtags = remember(post.hashtags) {
        LuminaRepository.parseHashtagList(post.hashtags)
    }

    var optimisticLiked by remember(post.id, isLikedByMe) { mutableStateOf<Boolean?>(null) }
    var optimisticSaved by remember(post.id, isSavedByMe) { mutableStateOf<Boolean?>(null) }
    val effectiveLiked = optimisticLiked ?: isLikedByMe
    val effectiveSaved = optimisticSaved ?: isSavedByMe
    val effectiveLikesCount = remember(likesCount, isLikedByMe, effectiveLiked) {
        when {
            effectiveLiked && !isLikedByMe -> likesCount + 1
            !effectiveLiked && isLikedByMe -> (likesCount - 1).coerceAtLeast(0)
            else -> likesCount
        }
    }

    val handleHeartToggle = {
        optimisticLiked = !effectiveLiked
        onToggleLike()
    }

    val handleSaveToggle = {
        optimisticSaved = !effectiveSaved
        onToggleSave()
    }

    val handleSharePost = {
        PostDeepLinkHelper.sharePostDeepLink(
            context = context,
            post = post,
            authorUsername = authorUsername,
            normalizedHashtags = normalizedHashtags
        )
    }

    val handleCopyLink = {
        PostDeepLinkHelper.copyPostDeepLinkToClipboard(context, post.id)
        Toast.makeText(context, "Post link copied", Toast.LENGTH_SHORT).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .widthIn(max = 520.dp)
                .border(1.dp, colorScheme.outline, RoundedCornerShape(26.dp))
                .testTag("individual_post_viewer_modal_${post.id}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (onAuthorClick != null) {
                                    Modifier.clickable(onClick = onAuthorClick)
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 2.dp)
                    ) {
                        LuminaAvatar(
                            avatarData = authorAvatar,
                            displayName = authorDisplayName,
                            size = 38.dp,
                            showBorderRing = true
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = authorDisplayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "@$authorUsername",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "•",
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                                PostElapsedTimeText(
                                    timestamp = post.createdAt,
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                            if (post.locationTag.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            LocationHelper.openLocationInMaps(context, post.locationTag)
                                        }
                                        .padding(vertical = 1.dp)
                                        .testTag("post_viewer_location_${post.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = "Find location on map",
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = post.locationTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (!isOwnPost && onToggleFollowAuthor != null) {
                            FeedFollowToggleButton(
                                targetUserId = post.userId,
                                isFollowing = isFollowingAuthor,
                                compact = true,
                                onToggleFollow = onToggleFollowAuthor
                            )
                        }
                        PostOptionsMenuButton(
                            postId = post.id,
                            isOwnPost = isOwnPost,
                            isSaved = effectiveSaved,
                            isReported = isReportedByMe,
                            compact = false,
                            onSharePost = handleSharePost,
                            onCopyLink = handleCopyLink,
                            onToggleSave = handleSaveToggle,
                            onReportPost = onReportClick,
                            onDeletePost = if (isOwnPost) onDelete else null
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = colorScheme.onSurface
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatioFloat.coerceIn(0.65f, 1.9f))
                        .background(colorScheme.surfaceVariant)
                ) {
                    LuminaPhotoImage(
                        imageData = post.displayImageSource,
                        contentDescription = post.caption,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(modifier = Modifier.padding(14.dp)) {
                    // Clean zero-wrap action row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PostHeartLikeButton(
                                postId = post.id,
                                isLiked = effectiveLiked,
                                likesCount = effectiveLikesCount,
                                onToggleLike = handleHeartToggle
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(colorScheme.surfaceVariant)
                                    .clickable(onClick = onOpenComments)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = "Comments",
                                    tint = colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = formatCompactCount(commentsCount),
                                    color = colorScheme.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            IconButton(
                                onClick = handleSharePost,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.surfaceVariant)
                                    .testTag("post_viewer_share_button_${post.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share Post",
                                    tint = colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        PostBookmarkButton(
                            postId = post.id,
                            isSaved = effectiveSaved,
                            onToggleSave = handleSaveToggle
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    PostElapsedTimeBadge(
                        timestamp = post.createdAt,
                        showIcon = true,
                        showExactDate = true,
                        textColor = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        modifier = Modifier.testTag("post_viewer_elapsed_time_${post.id}")
                    )

                    if (post.caption.isNotBlank() || normalizedHashtags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ExpandableCaptionAndHashtags(
                            caption = post.caption,
                            hashtags = normalizedHashtags,
                            collapsedMaxLines = 3,
                            collapsedHashtagLimit = 4,
                            compact = false,
                            textColor = colorScheme.onSurface,
                            accentColor = colorScheme.primary,
                            testTagPrefix = "viewer_caption_${post.id}"
                        )
                    }
                }
            }
        }
    }
}
