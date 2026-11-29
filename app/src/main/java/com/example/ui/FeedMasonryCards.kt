package com.example.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LocationHelper
import com.example.data.LuminaAspectRatio
import com.example.data.Post
import kotlinx.coroutines.delay

/**
 * Immutable UI projection models eliminate unstable Firebase Timestamp / Map / List parameters
 * so Jetpack Compose marks every feed card 100% skippable during scroll & state updates.
 */
@Immutable
internal data class FeedCollaboratorUi(
    val toUserId: String,
    val toUsername: String,
    val requestType: String
)

@Immutable
internal data class FeedTaggedUserUi(
    val handle: String,
    val resolvedUserId: String?
)

@Immutable
internal data class FeedCommentPreviewUi(
    val id: String,
    val commenterHandle: String,
    val text: String
)

@Immutable
internal data class FeedPostUiModel(
    val postId: String,
    val userId: String,
    val displayImageSource: String,
    val caption: String,
    val locationTag: String,
    val aspectRatioLabel: String,
    val commentsEnabled: Boolean,
    val elapsedTimeLabel: String,
    val authorUsername: String,
    val authorDisplayName: String,
    val authorAvatar: String,
    val headerTitle: String,
    val isOwnPost: Boolean,
    val isFollowingAuthor: Boolean,
    val likesCount: Int,
    val isLikedByMe: Boolean,
    val isSavedByMe: Boolean,
    val isReportedByMe: Boolean,
    val commentsCount: Int,
    val tileIndex: Int,
    val span: Int,
    val normalizedHashtags: List<String>,
    val acceptedCollaborators: List<FeedCollaboratorUi>,
    val taggedUsers: List<FeedTaggedUserUi>,
    val recentComments: List<FeedCommentPreviewUi>
)

@Immutable
internal data class FeedCreatorPreviewUi(
    val userId: String,
    val displayName: String,
    val handle: String,
    val avatarBase64: String,
    val isFollowing: Boolean
)

@Immutable
internal data class FeedCreatorsStripUi(
    val creators: List<FeedCreatorPreviewUi>
)

/**
 * Single remembered @Stable callback holder shared across all visible feed cards,
 * eliminating per-item inline lambda allocations inside LazyVerticalGrid.
 */
@Stable
internal class FeedCardActions(
    val onOpenUserProfile: (String) -> Unit,
    val onToggleFollow: (String) -> Unit,
    val onToggleLike: (String) -> Unit,
    val onToggleSave: (String) -> Unit,
    val onReportPost: (String) -> Unit,
    val onOpenComments: (String) -> Unit,
    val onOpenPostDetail: (String) -> Unit,
    val onDeletePost: (String) -> Unit,
    val onSharePost: (String) -> Unit
)

/**
 * Computes deterministic, zero-orphan column spans for a masonry-style LazyVerticalGrid.
 * Full-width featured hero cards alternate cleanly with multi-column masonry cards,
 * and wide landscape posts automatically span full width without leaving awkward half-gaps.
 */
internal fun computeMasonryGridSpans(
    posts: List<Post>,
    columns: Int,
    masonryEnabled: Boolean
): List<Int> {
    if (posts.isEmpty()) return emptyList()
    if (!masonryEnabled || columns <= 1) {
        return List(posts.size) { columns.coerceAtLeast(1) }
    }

    val spans = MutableList(posts.size) { 1 }
    var colCursor = 0
    for (index in posts.indices) {
        val remaining = posts.size - index
        val ratio = LuminaAspectRatio.fromLabel(posts[index].aspectRatioLabel).ratioFloat
        val isWidePhoto = ratio >= 1.45f

        if (colCursor == 0) {
            val shouldBeHero = remaining == 1 ||
                isWidePhoto ||
                (index == 0 && remaining >= columns + 1) ||
                (index > 0 && index % 5 == 0 && remaining >= columns + 1)
            if (shouldBeHero) {
                spans[index] = columns
                colCursor = 0
            } else {
                spans[index] = 1
                colCursor = 1
            }
        } else {
            if (remaining == 1) {
                spans[index] = (columns - colCursor).coerceAtLeast(1)
                colCursor = 0
            } else {
                spans[index] = 1
                colCursor = (colCursor + 1) % columns
            }
        }
    }
    return spans
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompactMasonryPostCard(
    item: FeedPostUiModel,
    actions: FeedCardActions
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    val rawAspect = LuminaAspectRatio.fromLabel(item.aspectRatioLabel).ratioFloat
    val tileAspectRatio = remember(item.aspectRatioLabel, item.tileIndex) {
        when {
            rawAspect <= 0.78f -> 0.76f
            rawAspect < 0.95f -> 0.82f
            rawAspect > 1.15f -> 1.05f
            else -> if (item.tileIndex % 3 == 1) 0.86f else 0.94f
        }
    }

    var showDoubleTapHeart by remember(item.postId) { mutableStateOf(false) }
    var optimisticLiked by remember(item.postId, item.isLikedByMe) { mutableStateOf<Boolean?>(null) }
    var optimisticSaved by remember(item.postId, item.isSavedByMe) { mutableStateOf<Boolean?>(null) }

    val effectiveLiked = optimisticLiked ?: item.isLikedByMe
    val effectiveSaved = optimisticSaved ?: item.isSavedByMe
    val effectiveLikesCount = remember(item.likesCount, item.isLikedByMe, effectiveLiked) {
        when {
            effectiveLiked && !item.isLikedByMe -> item.likesCount + 1
            !effectiveLiked && item.isLikedByMe -> (item.likesCount - 1).coerceAtLeast(0)
            else -> item.likesCount
        }
    }

    val handleHeartToggle = remember(item.postId, effectiveLiked, actions) {
        {
            optimisticLiked = !effectiveLiked
            actions.onToggleLike(item.postId)
        }
    }
    val handleSaveToggle = remember(item.postId, effectiveSaved, actions) {
        {
            optimisticSaved = !effectiveSaved
            actions.onToggleSave(item.postId)
        }
    }
    val copyPostLink = remember(item.postId, context) {
        {
            PostDeepLinkHelper.copyPostDeepLinkToClipboard(context, item.postId)
            Toast.makeText(context, "Post link copied", Toast.LENGTH_SHORT).show()
        }
    }

    val saveIconScale by animateFloatAsState(
        targetValue = if (effectiveSaved) 1.16f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "masonrySaveScale"
    )

    LaunchedEffect(showDoubleTapHeart) {
        if (showDoubleTapHeart) {
            delay(700)
            showDoubleTapHeart = false
        }
    }

    val cardShape = RoundedCornerShape(20.dp)

    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(0.8.dp, colorScheme.outline.copy(alpha = 0.55f), cardShape)
            .testTag("feed_post_card_${item.postId}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Full-bleed Editorial Photo Header with Overlay Badges
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(tileAspectRatio)
                    .background(Color.Black)
                    .pointerInput(item.postId, effectiveLiked) {
                        detectTapGestures(
                            onTap = { actions.onOpenPostDetail(item.postId) },
                            onDoubleTap = {
                                showDoubleTapHeart = true
                                if (!effectiveLiked) handleHeartToggle()
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                LuminaPhotoImage(
                    imageData = item.displayImageSource,
                    contentDescription = item.caption.ifBlank { "Photo by @${item.authorUsername}" },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.36f))
                            )
                        )
                )

                // Top-left: Compact elapsed time badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = item.elapsedTimeLabel,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("post_elapsed_time_${item.postId}")
                    )
                }

                // Top-right: Quick-save bookmark circle (GPU graphicsLayer scale)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.54f))
                        .clickable(onClick = handleSaveToggle)
                        .testTag("save_post_button_${item.postId}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (effectiveSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (effectiveSaved) "Remove from Saved" else "Save Post",
                        tint = if (effectiveSaved) colorScheme.primary else Color.White,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                scaleX = saveIconScale
                                scaleY = saveIconScale
                            }
                    )
                }

                // Bottom-left: Aspect ratio / Reel pill if noteworthy
                if (item.aspectRatioLabel == "9:16" || item.acceptedCollaborators.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.aspectRatioLabel == "9:16") {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.58f)
                            ) {
                                Text(
                                    text = "Reel",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (item.acceptedCollaborators.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = colorScheme.primary.copy(alpha = 0.88f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = "Collaboration",
                                        tint = colorScheme.onPrimary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Collab",
                                        color = colorScheme.onPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showDoubleTapHeart,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.94f),
                        modifier = Modifier.size(64.dp)
                    )
                }
            }

            // 2. Spacious, Well-Padded Text & Metadata Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { actions.onOpenPostDetail(item.postId) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.clickable { actions.onOpenUserProfile(item.userId) }) {
                        LuminaAvatar(
                            avatarData = item.authorAvatar,
                            displayName = item.authorDisplayName,
                            size = 28.dp,
                            showBorderRing = true
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { actions.onOpenUserProfile(item.userId) },
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = item.authorDisplayName,
                            color = colorScheme.onSurface,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${item.authorUsername}",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (!item.isOwnPost) {
                            FeedFollowToggleButton(
                                targetUserId = item.userId,
                                isFollowing = item.isFollowingAuthor,
                                compact = true,
                                onToggleFollow = { actions.onToggleFollow(item.userId) }
                            )
                        }
                        PostOptionsMenuButton(
                            postId = item.postId,
                            isOwnPost = item.isOwnPost,
                            isSaved = effectiveSaved,
                            isReported = item.isReportedByMe,
                            compact = true,
                            onSharePost = { actions.onSharePost(item.postId) },
                            onCopyLink = copyPostLink,
                            onToggleSave = handleSaveToggle,
                            onReportPost = { actions.onReportPost(item.postId) },
                            onDeletePost = if (item.isOwnPost) ({ actions.onDeletePost(item.postId) }) else null
                        )
                    }
                }

                if (item.locationTag.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { LocationHelper.openLocationInMaps(context, item.locationTag) }
                            .padding(vertical = 1.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = "Find location on map",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = item.locationTag,
                            color = colorScheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                ExpandableCaptionAndHashtags(
                    caption = item.caption,
                    hashtags = item.normalizedHashtags,
                    collapsedMaxLines = 2,
                    collapsedHashtagLimit = 2,
                    compact = true,
                    testTagPrefix = "compact_post_${item.postId}"
                )

                HorizontalDivider(
                    color = colorScheme.outline.copy(alpha = 0.30f),
                    thickness = 0.6.dp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PostHeartLikeButton(
                            postId = item.postId,
                            isLiked = effectiveLiked,
                            likesCount = effectiveLikesCount,
                            compact = true,
                            onToggleLike = handleHeartToggle
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colorScheme.surfaceVariant)
                                .clickable { actions.onOpenComments(item.postId) }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("comment_button_${item.postId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = "Comments",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = formatCompactCount(item.commentsCount),
                                color = colorScheme.onSurface,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surfaceVariant)
                            .clickable { actions.onSharePost(item.postId) }
                            .testTag("share_post_button_${item.postId}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share Post",
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FeaturedMasonryPostCard(
    item: FeedPostUiModel,
    actions: FeedCardActions
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    val aspectRatioFloat = LuminaAspectRatio.fromLabel(item.aspectRatioLabel).ratioFloat

    var showDoubleTapHeart by remember(item.postId) { mutableStateOf(false) }
    var optimisticLiked by remember(item.postId, item.isLikedByMe) { mutableStateOf<Boolean?>(null) }
    var optimisticSaved by remember(item.postId, item.isSavedByMe) { mutableStateOf<Boolean?>(null) }

    val effectiveLiked = optimisticLiked ?: item.isLikedByMe
    val effectiveSaved = optimisticSaved ?: item.isSavedByMe
    val effectiveLikesCount = remember(item.likesCount, item.isLikedByMe, effectiveLiked) {
        when {
            effectiveLiked && !item.isLikedByMe -> item.likesCount + 1
            !effectiveLiked && item.isLikedByMe -> (item.likesCount - 1).coerceAtLeast(0)
            else -> item.likesCount
        }
    }

    val handleHeartToggle = remember(item.postId, effectiveLiked, actions) {
        {
            optimisticLiked = !effectiveLiked
            actions.onToggleLike(item.postId)
        }
    }
    val handleSaveToggle = remember(item.postId, effectiveSaved, actions) {
        {
            optimisticSaved = !effectiveSaved
            actions.onToggleSave(item.postId)
        }
    }
    val copyPostLink = remember(item.postId, context) {
        {
            PostDeepLinkHelper.copyPostDeepLinkToClipboard(context, item.postId)
            Toast.makeText(context, "Post link copied", Toast.LENGTH_SHORT).show()
        }
    }

    val saveIconScale by animateFloatAsState(
        targetValue = if (effectiveSaved) 1.14f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "featuredSaveIconScale"
    )

    LaunchedEffect(showDoubleTapHeart) {
        if (showDoubleTapHeart) {
            delay(750)
            showDoubleTapHeart = false
        }
    }

    val cardShape = RoundedCornerShape(24.dp)

    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(0.8.dp, colorScheme.outline.copy(alpha = 0.55f), cardShape)
            .testTag("feed_post_card_${item.postId}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Spacious Author Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.clickable { actions.onOpenUserProfile(item.userId) }) {
                    LuminaAvatar(
                        avatarData = item.authorAvatar,
                        displayName = item.authorDisplayName,
                        size = 44.dp,
                        showBorderRing = true
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { actions.onOpenUserProfile(item.userId) },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.headerTitle,
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "@${item.authorUsername}",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "•",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                        Text(
                            text = item.elapsedTimeLabel,
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("post_elapsed_time_${item.postId}")
                        )
                    }
                    if (item.locationTag.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { LocationHelper.openLocationInMaps(context, item.locationTag) }
                                .padding(vertical = 1.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "Find location on map",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = item.locationTag,
                                color = colorScheme.primary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!item.isOwnPost) {
                        FeedFollowToggleButton(
                            targetUserId = item.userId,
                            isFollowing = item.isFollowingAuthor,
                            compact = false,
                            onToggleFollow = { actions.onToggleFollow(item.userId) }
                        )
                    }
                    PostOptionsMenuButton(
                        postId = item.postId,
                        isOwnPost = item.isOwnPost,
                        isSaved = effectiveSaved,
                        isReported = item.isReportedByMe,
                        compact = false,
                        onSharePost = { actions.onSharePost(item.postId) },
                        onCopyLink = copyPostLink,
                        onToggleSave = handleSaveToggle,
                        onReportPost = { actions.onReportPost(item.postId) },
                        onDeletePost = if (item.isOwnPost) ({ actions.onDeletePost(item.postId) }) else null
                    )
                }
            }

            // 2. Crisp Edge-to-Edge Featured Media
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .aspectRatio(
                        aspectRatioFloat.coerceIn(0.72f, 1.85f),
                        matchHeightConstraintsFirst = aspectRatioFloat < 0.8f
                    )
                    .background(Color.Black)
                    .pointerInput(item.postId, effectiveLiked) {
                        detectTapGestures(
                            onTap = { actions.onOpenPostDetail(item.postId) },
                            onDoubleTap = {
                                showDoubleTapHeart = true
                                if (!effectiveLiked) handleHeartToggle()
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                LuminaPhotoImage(
                    imageData = item.displayImageSource,
                    contentDescription = item.caption.ifBlank { "Photo by @${item.authorUsername}" },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                if (item.aspectRatioLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.56f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = if (item.aspectRatioLabel == "9:16") "Reel 9:16" else item.aspectRatioLabel,
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showDoubleTapHeart,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.94f),
                        modifier = Modifier.size(84.dp)
                    )
                }
            }

            // 3. Balanced Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PostHeartLikeButton(
                        postId = item.postId,
                        isLiked = effectiveLiked,
                        likesCount = effectiveLikesCount,
                        onToggleLike = handleHeartToggle
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colorScheme.surfaceVariant)
                            .clickable { actions.onOpenComments(item.postId) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("comment_button_${item.postId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = "Comments",
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formatCompactCount(item.commentsCount),
                            color = colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surfaceVariant)
                            .clickable { actions.onSharePost(item.postId) }
                            .testTag("share_post_button_${item.postId}"),
                        contentAlignment = Alignment.Center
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
                    postId = item.postId,
                    isSaved = effectiveSaved,
                    iconScale = saveIconScale,
                    showLabel = false,
                    onToggleSave = handleSaveToggle
                )
            }

            // 4. Generously Spaced Caption, #Hashtags, Collaborators & Comments
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (effectiveLikesCount > 0) {
                    Text(
                        text = if (effectiveLikesCount == 1) "1 like" else "${formatCompactCount(effectiveLikesCount)} likes",
                        color = colorScheme.onSurface,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                ExpandableCaptionAndHashtags(
                    caption = item.caption,
                    hashtags = item.normalizedHashtags,
                    authorPrefix = item.authorUsername,
                    collapsedMaxLines = 2,
                    collapsedHashtagLimit = 3,
                    compact = false,
                    testTagPrefix = "featured_post_${item.postId}"
                )

                if (item.acceptedCollaborators.isNotEmpty() || item.taggedUsers.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        item.acceptedCollaborators.forEach { collab ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = colorScheme.primary.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { actions.onOpenUserProfile(collab.toUserId) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Collab @${collab.toUsername}",
                                        color = colorScheme.primary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        item.taggedUsers.forEach { tagged ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = tagged.resolvedUserId != null) {
                                        tagged.resolvedUserId?.let { actions.onOpenUserProfile(it) }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonOutline,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "@${tagged.handle}",
                                        color = colorScheme.onSurface,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                if (item.recentComments.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { actions.onOpenComments(item.postId) }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (item.commentsCount > 2) {
                                Text(
                                    text = "View all ${item.commentsCount} comments",
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            item.recentComments.forEach { comment ->
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = colorScheme.primary, fontWeight = FontWeight.Bold)) {
                                            append("@${comment.commenterHandle}  ")
                                        }
                                        withStyle(SpanStyle(color = colorScheme.onSurface.copy(alpha = 0.9f))) {
                                            append(comment.text)
                                        }
                                    },
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else if (item.commentsEnabled) {
                    Text(
                        text = "Add a comment...",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        modifier = Modifier
                            .clickable { actions.onOpenComments(item.postId) }
                            .padding(vertical = 2.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clickable { actions.onOpenPostDetail(item.postId) }
                            .testTag("post_footer_elapsed_time_${item.postId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = item.elapsedTimeLabel,
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Text(
                        text = "View post",
                        color = colorScheme.primary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { actions.onOpenPostDetail(item.postId) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("view_individual_post_button_${item.postId}")
                    )
                }
            }
        }
    }
}

@Composable
internal fun MasonryFeedLoadingGrid(columns: Int) {
    val colorScheme = MaterialTheme.colorScheme
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 114.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
            ) {}
        }
        items(4) { index ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colorScheme.surfaceVariant.copy(alpha = 0.48f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (index % 2 == 0) 248.dp else 224.dp)
            ) {}
        }
    }
}

@Composable
internal fun FeedFollowToggleButton(
    targetUserId: String,
    isFollowing: Boolean,
    compact: Boolean = false,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var optimisticFollowing by remember(targetUserId) { mutableStateOf(isFollowing) }
    var bounceActive by remember(targetUserId) { mutableStateOf(false) }

    LaunchedEffect(isFollowing) {
        optimisticFollowing = isFollowing
    }

    LaunchedEffect(bounceActive) {
        if (bounceActive) {
            delay(150)
            bounceActive = false
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (bounceActive) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "feed_follow_scale"
    )

    val containerColor by animateColorAsState(
        targetValue = if (optimisticFollowing) colorScheme.surfaceVariant else colorScheme.primary,
        label = "feed_follow_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (optimisticFollowing) colorScheme.onSurface else colorScheme.onPrimary,
        label = "feed_follow_fg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (optimisticFollowing) colorScheme.outlineVariant else Color.Transparent,
        label = "feed_follow_border"
    )

    val labelText = if (optimisticFollowing) "Following" else "Follow"

    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = if (optimisticFollowing) BorderStroke(1.dp, borderColor) else null,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                optimisticFollowing = !optimisticFollowing
                bounceActive = true
                onToggleFollow()
            }
            .testTag("feed_follow_button_$targetUserId")
    ) {
        Row(
            modifier = Modifier
                .animateContentSize()
                .padding(
                    horizontal = if (compact) 10.dp else 13.dp,
                    vertical = if (compact) 5.dp else 7.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)
        ) {
            Icon(
                imageVector = if (optimisticFollowing) Icons.Rounded.Check else Icons.Rounded.PersonAddAlt1,
                contentDescription = if (optimisticFollowing) "Unfollow user" else "Follow user",
                tint = contentColor,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Text(
                text = labelText,
                color = contentColor,
                fontSize = if (compact) 11.sp else 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun FeedCreatorsPreviewStrip(
    stripUi: FeedCreatorsStripUi,
    onOpenUserProfile: (String) -> Unit,
    onToggleFollow: (String) -> Unit
) {
    if (stripUi.creators.isEmpty()) return
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
            .testTag("feed_creators_preview_strip"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Suggested",
            color = colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(
                items = stripUi.creators,
                key = { it.userId },
                contentType = { "creator_preview_card" }
            ) { creator ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenUserProfile(creator.userId) }
                        .testTag("feed_user_preview_card_${creator.userId}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LuminaAvatar(
                            avatarData = creator.avatarBase64,
                            displayName = creator.displayName,
                            size = 52.dp,
                            showBorderRing = true
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = creator.displayName,
                                color = colorScheme.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "@${creator.handle}",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        FeedFollowToggleButton(
                            targetUserId = creator.userId,
                            isFollowing = creator.isFollowing,
                            compact = true,
                            onToggleFollow = { onToggleFollow(creator.userId) },
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
