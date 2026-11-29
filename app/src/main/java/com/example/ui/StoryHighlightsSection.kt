package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Post
import com.example.data.StoryHighlight
import com.example.data.UserProfile

private const val HIGHLIGHT_SLIDE_DURATION_MS = 5000
private const val HIGHLIGHT_MAX_TITLE_LENGTH = 32
private const val HIGHLIGHT_MAX_POSTS = 30

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProfileStoryHighlightsRow(
    highlights: List<StoryHighlight>,
    postsById: Map<String, Post>,
    isOwnProfile: Boolean,
    onAddHighlight: () -> Unit,
    onOpenHighlight: (StoryHighlight) -> Unit,
    onEditHighlight: (StoryHighlight) -> Unit
) {
    if (!isOwnProfile && highlights.isEmpty()) return

    val colorScheme = MaterialTheme.colorScheme
    val ringBrush = remember(colorScheme.primary, colorScheme.secondary) {
        Brush.linearGradient(colors = listOf(colorScheme.primary, colorScheme.secondary))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .testTag("story_highlights_section")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Highlights",
                color = colorScheme.onBackground,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            if (highlights.isNotEmpty()) {
                Text(
                    text = "${highlights.size}",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("story_highlights_row"),
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isOwnProfile) {
                item(key = "add_highlight_tile") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onAddHighlight)
                            .padding(vertical = 2.dp)
                            .testTag("add_story_highlight_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant)
                                .border(1.5.dp, colorScheme.outline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "New highlight",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "New",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            items(highlights, key = { it.id }) { highlight ->
                val resolvedCover = highlight.displayCoverSource.ifBlank {
                    highlight.postIds.firstNotNullOfOrNull { postId ->
                        postsById[postId]?.displayImageSource?.takeIf { it.isNotBlank() }
                    }.orEmpty()
                }
                val itemCount = highlight.postIds.size

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onClick = { onOpenHighlight(highlight) },
                            onLongClick = if (isOwnProfile) {
                                { onEditHighlight(highlight) }
                            } else {
                                null
                            }
                        )
                        .padding(vertical = 2.dp)
                        .testTag("story_highlight_item_${highlight.id}")
                ) {
                    Box(
                        modifier = Modifier.size(66.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(2.dp, ringBrush, CircleShape)
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (resolvedCover.isNotBlank()) {
                                LuminaPhotoImage(
                                    imageData = resolvedCover,
                                    contentDescription = highlight.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = highlight.title,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        if (itemCount > 1) {
                            Surface(
                                shape = CircleShape,
                                color = colorScheme.surface,
                                shadowElevation = 1.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .border(1.dp, colorScheme.outline.copy(alpha = 0.7f), CircleShape)
                            ) {
                                Text(
                                    text = "$itemCount",
                                    color = colorScheme.onSurface,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = highlight.title.ifBlank { "Highlight" },
                        color = colorScheme.onBackground,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun StoryHighlightViewerDialog(
    highlight: StoryHighlight,
    resolvedPosts: List<Post>,
    ownerProfile: UserProfile,
    isOwnProfile: Boolean,
    onDismiss: () -> Unit,
    onOpenPost: (Post) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var currentIndex by remember(highlight.id) { mutableIntStateOf(0) }
    var isPaused by remember(highlight.id) { mutableStateOf(false) }
    var showDeleteConfirm by remember(highlight.id) { mutableStateOf(false) }
    val slideProgress = remember(highlight.id, currentIndex) { Animatable(0f) }

    val safeIndex = if (resolvedPosts.isEmpty()) 0 else currentIndex.coerceIn(0, resolvedPosts.lastIndex)
    val activePost = resolvedPosts.getOrNull(safeIndex)

    LaunchedEffect(highlight.id, safeIndex, resolvedPosts.size, isPaused, showDeleteConfirm) {
        if (resolvedPosts.isEmpty() || isPaused || showDeleteConfirm) return@LaunchedEffect
        val remainingFraction = (1f - slideProgress.value).coerceIn(0f, 1f)
        val remainingMs = (HIGHLIGHT_SLIDE_DURATION_MS * remainingFraction).toInt().coerceAtLeast(1)
        slideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
        )
        if (safeIndex < resolvedPosts.lastIndex) {
            currentIndex = safeIndex + 1
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("story_highlight_viewer_dialog")
        ) {
            if (activePost != null) {
                LuminaPhotoImage(
                    imageData = activePost.displayImageSource,
                    contentDescription = activePost.caption.ifBlank { highlight.title },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                // Tap left/right to navigate slides, press-and-hold to pause
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(highlight.id, safeIndex, resolvedPosts.size) {
                            detectTapGestures(
                                onPress = {
                                    isPaused = true
                                    tryAwaitRelease()
                                    isPaused = false
                                },
                                onTap = { offset ->
                                    if (offset.x < size.width * 0.32f) {
                                        if (safeIndex > 0) {
                                            currentIndex = safeIndex - 1
                                        }
                                    } else {
                                        if (safeIndex < resolvedPosts.lastIndex) {
                                            currentIndex = safeIndex + 1
                                        } else {
                                            onDismiss()
                                        }
                                    }
                                }
                            )
                        }
                )
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No posts available in this highlight.",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    if (isOwnProfile) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onEdit,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Edit")
                            }
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Delete", color = Color.White)
                            }
                        }
                    }
                }
            }

            // Top scrim + segmented progress + header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                if (resolvedPosts.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        resolvedPosts.indices.forEach { index ->
                            val fill = when {
                                index < safeIndex -> 1f
                                index == safeIndex -> slideProgress.value
                                else -> 0f
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.3f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(fill)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val coverSource = highlight.displayCoverSource.ifBlank {
                        activePost?.displayImageSource.orEmpty()
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (coverSource.isNotBlank()) {
                            LuminaPhotoImage(
                                imageData = coverSource,
                                contentDescription = highlight.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = highlight.title.ifBlank { "Highlight" },
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = buildString {
                            val handle = ownerProfile.username.ifBlank { "user" }
                            append("@$handle")
                            if (resolvedPosts.isNotEmpty()) {
                                append("  •  ${safeIndex + 1}/${resolvedPosts.size}")
                            }
                        }
                        Text(
                            text = subtitle,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isOwnProfile) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("highlight_viewer_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit highlight",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("highlight_viewer_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete highlight",
                                tint = Color.White
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("highlight_viewer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close highlight",
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom caption + View Post action
            if (activePost != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activePost.locationTag.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = activePost.locationTag,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (activePost.caption.isNotBlank()) {
                        Text(
                            text = activePost.caption,
                            color = Color.White,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            onClick = { onOpenPost(activePost) },
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.testTag("highlight_view_post_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "View Post",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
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

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Delete highlight?",
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "Your posts will remain on your profile.",
                    color = colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.error,
                        contentColor = colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_highlight_button")
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryHighlightEditorSheet(
    existingHighlight: StoryHighlight?,
    availablePosts: List<Post>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, selectedPosts: List<Post>, coverPost: Post?) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val postsById = remember(availablePosts) { availablePosts.associateBy { it.id } }

    var title by remember(existingHighlight?.id) {
        mutableStateOf(existingHighlight?.title.orEmpty().take(HIGHLIGHT_MAX_TITLE_LENGTH))
    }
    var selectedPostIds by remember(existingHighlight?.id, availablePosts) {
        val initialIds = existingHighlight?.postIds
            ?.filter { it in postsById }
            ?.distinct()
            ?.take(HIGHLIGHT_MAX_POSTS)
            .orEmpty()
        mutableStateOf(initialIds)
    }
    var coverPostId by remember(existingHighlight?.id, availablePosts) {
        val matchedCover = existingHighlight?.let { hl ->
            availablePosts.firstOrNull { post ->
                post.id in hl.postIds && (
                    (hl.coverImageUrl.isNotBlank() && post.imageUrl == hl.coverImageUrl) ||
                        (hl.coverImageBase64.isNotBlank() && post.imageBase64 == hl.coverImageBase64)
                    )
            }?.id
        } ?: existingHighlight?.postIds?.firstOrNull { it in postsById }
        mutableStateOf(matchedCover)
    }
    var showDeleteConfirm by remember(existingHighlight?.id) { mutableStateOf(false) }

    val selectedPosts = remember(selectedPostIds, postsById) {
        selectedPostIds.mapNotNull { postsById[it] }
    }
    val effectiveCoverPost = remember(coverPostId, selectedPosts) {
        selectedPosts.firstOrNull { it.id == coverPostId } ?: selectedPosts.firstOrNull()
    }
    val canSave = !isSaving && title.trim().isNotEmpty() && selectedPosts.isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = colorScheme.surface,
        modifier = Modifier.testTag("story_highlight_editor_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 4.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (existingHighlight == null) "New Highlight" else "Edit Highlight",
                    color = colorScheme.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (existingHighlight != null && onDelete != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            enabled = !isSaving,
                            modifier = Modifier.testTag("delete_story_highlight_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete highlight",
                                tint = colorScheme.error
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onSave(title.trim(), selectedPosts, effectiveCoverPost)
                        },
                        enabled = canSave,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("save_story_highlight_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = "Save",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Cover Preview + Title Input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val previewSource = effectiveCoverPost?.displayImageSource
                    ?: existingHighlight?.displayCoverSource.orEmpty()

                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surfaceVariant)
                        .border(2.dp, colorScheme.primary.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (previewSource.isNotBlank()) {
                        LuminaPhotoImage(
                            imageData = previewSource,
                            contentDescription = "Highlight cover preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = "Highlight cover placeholder",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { next ->
                        if (next.length <= HIGHLIGHT_MAX_TITLE_LENGTH) {
                            title = next
                        }
                    },
                    label = { Text("Title") },
                    placeholder = { Text("Travel, Favorites, Mood...") },
                    singleLine = true,
                    supportingText = {
                        Text(
                            text = "${title.length}/$HIGHLIGHT_MAX_TITLE_LENGTH",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("highlight_title_input")
                )
            }

            // Cover Picker Strip (when 2+ posts are selected)
            if (selectedPosts.size >= 2) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Cover",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(selectedPosts, key = { "cover_${it.id}" }) { post ->
                        val isCover = effectiveCoverPost?.id == post.id
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (isCover) 2.5.dp else 1.dp,
                                    color = if (isCover) colorScheme.primary else colorScheme.outline,
                                    shape = CircleShape
                                )
                                .padding(2.dp)
                                .clip(CircleShape)
                                .clickable { coverPostId = post.id }
                                .testTag("highlight_cover_option_${post.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            LuminaPhotoImage(
                                imageData = post.displayImageSource,
                                contentDescription = "Select cover",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isCover) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.28f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected cover",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select posts",
                    color = colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${selectedPosts.size}/$HIGHLIGHT_MAX_POSTS selected",
                    color = colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (availablePosts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "Share a post first to create a highlight.",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 360.dp)
                        .testTag("highlight_post_picker_grid")
                ) {
                    items(availablePosts, key = { it.id }) { post ->
                        val selectionOrder = selectedPostIds.indexOf(post.id)
                        val isSelected = selectionOrder >= 0

                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 2.5.dp else 0.5.dp,
                                    color = if (isSelected) colorScheme.primary else colorScheme.outline.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (isSelected) {
                                        val updated = selectedPostIds.filterNot { it == post.id }
                                        selectedPostIds = updated
                                        if (coverPostId == post.id) {
                                            coverPostId = updated.firstOrNull()
                                        }
                                    } else if (selectedPostIds.size < HIGHLIGHT_MAX_POSTS) {
                                        val updated = selectedPostIds + post.id
                                        selectedPostIds = updated
                                        if (coverPostId == null) {
                                            coverPostId = post.id
                                        }
                                    }
                                }
                                .testTag("highlight_pick_post_${post.id}")
                        ) {
                            LuminaPhotoImage(
                                imageData = post.displayImageSource,
                                contentDescription = post.caption.ifBlank { "Post" },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colorScheme.primary.copy(alpha = 0.16f))
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) colorScheme.primary else Color.Black.copy(alpha = 0.45f)
                                    )
                                    .border(1.5.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Text(
                                        text = "${selectionOrder + 1}",
                                        color = colorScheme.onPrimary,
                                        fontSize = 11.sp,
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

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Delete highlight?",
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "Your posts will remain on your profile.",
                    color = colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.error,
                        contentColor = colorScheme.onError
                    )
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}
