package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.data.ImageUtils
import com.example.data.LocationHelper
import com.example.data.Story
import com.example.data.StoryView
import com.example.data.UserProfile
import com.example.ui.theme.LuminaBlue
import com.example.ui.theme.LuminaCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class UserStoryGroup(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarBase64: String,
    val stories: List<Story>,
    val hasUnseen: Boolean
)

fun groupActiveStoriesByAuthor(
    stories: List<Story>,
    usersById: Map<String, UserProfile>,
    currentUserId: String,
    viewedStoryIds: Set<String>
): List<UserStoryGroup> {
    val active = stories.filterNot { it.isExpired }
    if (active.isEmpty()) return emptyList()

    val grouped = active.groupBy { it.userId }
    return grouped.map { (authorId, authorStories) ->
        val sortedChronological = authorStories.sortedBy { it.createdAt?.seconds ?: 0L }
        val liveUser = usersById[authorId]
        val latest = sortedChronological.last()
        val username = (liveUser?.username?.ifBlank { latest.authorUsername } ?: latest.authorUsername)
            .ifBlank { "user" }
        val displayName = (liveUser?.displayName?.ifBlank { latest.authorDisplayName } ?: latest.authorDisplayName)
            .ifBlank { username }
        val avatar = liveUser?.avatarBase64?.ifBlank { latest.authorAvatarBase64 } ?: latest.authorAvatarBase64
        val hasUnseen = sortedChronological.any { it.id !in viewedStoryIds }
        UserStoryGroup(
            userId = authorId,
            username = username,
            displayName = displayName,
            avatarBase64 = avatar,
            stories = sortedChronological,
            hasUnseen = hasUnseen
        )
    }.sortedWith(
        compareByDescending<UserStoryGroup> { it.userId == currentUserId }
            .thenByDescending { it.hasUnseen }
            .thenByDescending { it.stories.maxOfOrNull { s -> s.createdAt?.seconds ?: 0L } ?: 0L }
    )
}

/**
 * Horizontal Stories Tray displayed at the top of the Home Feed.
 */
@Composable
fun HomeStoriesTray(
    currentProfile: UserProfile,
    storyGroups: List<UserStoryGroup>,
    onAddStory: () -> Unit,
    onOpenStoryGroup: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ownGroupIndex = remember(storyGroups, currentProfile.userId) {
        storyGroups.indexOfFirst { it.userId == currentProfile.userId }
    }
    val hasOwnStory = ownGroupIndex >= 0
    val ownGroup = if (hasOwnStory) storyGroups[ownGroupIndex] else null
    val otherGroups = remember(storyGroups, currentProfile.userId) {
        storyGroups.mapIndexedNotNull { idx, group ->
            if (group.userId == currentProfile.userId) null else idx to group
        }
    }

    val activeStoryRingBrush = remember(colorScheme.primary, colorScheme.secondary) {
        Brush.sweepGradient(
            colors = listOf(
                colorScheme.primary,
                LuminaCyan,
                colorScheme.secondary,
                LuminaBlue,
                colorScheme.primary
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_stories_tray"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Stories",
                color = colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onAddStory)
                    .testTag("stories_tray_add_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Story",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Add Story",
                        color = colorScheme.primary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            // Item 1: Your Story
            item(key = "your_story_slot") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            if (hasOwnStory) {
                                onOpenStoryGroup(ownGroupIndex)
                            } else {
                                onAddStory()
                            }
                        }
                        .padding(vertical = 2.dp)
                        .testTag("your_story_bubble")
                ) {
                    Box(
                        modifier = Modifier.size(66.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .then(
                                    if (hasOwnStory) {
                                        Modifier
                                            .border(2.5.dp, activeStoryRingBrush, CircleShape)
                                            .padding(4.dp)
                                    } else {
                                        Modifier
                                            .border(
                                                1.5.dp,
                                                colorScheme.outline.copy(alpha = 0.7f),
                                                CircleShape
                                            )
                                            .padding(3.dp)
                                    }
                                )
                                .clip(CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            LuminaAvatar(
                                avatarData = currentProfile.avatarBase64,
                                displayName = currentProfile.displayName.ifBlank { currentProfile.username },
                                size = 56.dp,
                                showBorderRing = false
                            )
                        }

                        // Quick "+" badge on bottom-right to always allow adding another story
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(23.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary)
                                .border(2.dp, colorScheme.background, CircleShape)
                                .clickable(onClick = onAddStory)
                                .testTag("your_story_plus_badge"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add new story",
                                tint = colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = if (hasOwnStory) "Your Story" else "Add Story",
                        color = colorScheme.onSurface,
                        fontSize = 11.5.sp,
                        fontWeight = if (ownGroup?.hasUnseen == true) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Other users' active stories
            items(
                items = otherGroups,
                key = { (_, group) -> group.userId }
            ) { (originalIndex, group) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenStoryGroup(originalIndex) }
                        .padding(vertical = 2.dp)
                        .testTag("story_bubble_${group.username}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .border(
                                width = if (group.hasUnseen) 2.5.dp else 1.5.dp,
                                brush = if (group.hasUnseen) {
                                    activeStoryRingBrush
                                } else {
                                    Brush.linearGradient(
                                        listOf(
                                            colorScheme.outline,
                                            colorScheme.outlineVariant
                                        )
                                    )
                                },
                                shape = CircleShape
                            )
                            .padding(4.dp)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        LuminaAvatar(
                            avatarData = group.avatarBase64,
                            displayName = group.displayName,
                            size = 56.dp,
                            showBorderRing = false
                        )
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = group.username,
                        color = if (group.hasUnseen) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp,
                        fontWeight = if (group.hasUnseen) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Launches the full-screen CameraX-integrated 24-hour Story capture & composer screen.
 */
@Composable
fun CreateStorySheet(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onPublishStory: (
        imageJpegBytes: ByteArray,
        fallbackBase64: String,
        caption: String,
        locationTag: String
    ) -> Unit
) {
    StoryCameraScreenDialog(
        isSaving = isSaving,
        onDismiss = onDismiss,
        onPublishStory = onPublishStory
    )
}

/**
 * Full-screen immersive Story Viewer Dialog with segmented progress bars,
 * tap-left/tap-right navigation, press-and-hold pause, clickable Maps location,
 * viewer list for own stories, and delete support.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryViewerDialog(
    storyGroups: List<UserStoryGroup>,
    initialGroupIndex: Int,
    currentProfile: UserProfile,
    onDismiss: () -> Unit,
    onMarkStoryViewed: (Story) -> Unit,
    onDeleteStory: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    observeStoryViews: (String) -> Flow<List<StoryView>> = { flowOf(emptyList()) }
) {
    if (storyGroups.isEmpty()) {
        onDismiss()
        return
    }

    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    var currentGroupIdx by remember(storyGroups, initialGroupIndex) {
        mutableIntStateOf(initialGroupIndex.coerceIn(0, storyGroups.lastIndex))
    }
    var currentSlideIdx by remember(currentGroupIdx) { mutableIntStateOf(0) }
    var slideProgress by remember(currentGroupIdx, currentSlideIdx) { mutableFloatStateOf(0f) }
    var isPaused by remember { mutableStateOf(false) }
    var showViewersSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val activeGroup = storyGroups.getOrNull(currentGroupIdx) ?: run {
        onDismiss()
        return
    }
    val safeSlideIdx = currentSlideIdx.coerceIn(0, activeGroup.stories.lastIndex)
    val activeStory = activeGroup.stories.getOrNull(safeSlideIdx) ?: run {
        onDismiss()
        return
    }
    val isOwnStory = activeStory.userId == currentProfile.userId

    val storyViewsFlow = remember(activeStory.id, isOwnStory) {
        if (isOwnStory) observeStoryViews(activeStory.id) else flowOf(emptyList())
    }
    val storyViews by storyViewsFlow.collectAsState(initial = emptyList())

    LaunchedEffect(activeStory.id) {
        onMarkStoryViewed(activeStory)
    }

    val advanceNext: () -> Unit = {
        if (safeSlideIdx < activeGroup.stories.lastIndex) {
            currentSlideIdx = safeSlideIdx + 1
            slideProgress = 0f
        } else if (currentGroupIdx < storyGroups.lastIndex) {
            currentGroupIdx += 1
            currentSlideIdx = 0
            slideProgress = 0f
        } else {
            onDismiss()
        }
    }

    val goPrevious: () -> Unit = {
        if (safeSlideIdx > 0) {
            currentSlideIdx = safeSlideIdx - 1
            slideProgress = 0f
        } else if (currentGroupIdx > 0) {
            val prevGroupIdx = currentGroupIdx - 1
            currentGroupIdx = prevGroupIdx
            currentSlideIdx = (storyGroups[prevGroupIdx].stories.lastIndex).coerceAtLeast(0)
            slideProgress = 0f
        } else {
            slideProgress = 0f
        }
    }

    // 5-second auto-advance per story slide
    LaunchedEffect(activeStory.id, isPaused, showViewersSheet, showDeleteConfirm) {
        if (isPaused || showViewersSheet || showDeleteConfirm) return@LaunchedEffect
        val stepMs = 40L
        val totalMs = 5000L
        var elapsed = (slideProgress * totalMs).toLong()
        while (elapsed < totalMs) {
            delay(stepMs)
            elapsed += stepMs
            slideProgress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        }
        advanceNext()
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
                .testTag("story_viewer_dialog")
        ) {
            // Story Image Background
            LuminaPhotoImage(
                imageData = activeStory.displayImageSource,
                contentDescription = activeStory.caption.ifBlank { "Story by @${activeGroup.username}" },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeStory.id) {
                        detectTapGestures(
                            onPress = {
                                isPaused = true
                                tryAwaitRelease()
                                isPaused = false
                            },
                            onTap = { offset ->
                                if (offset.x < size.width * 0.34f) {
                                    goPrevious()
                                } else {
                                    advanceNext()
                                }
                            }
                        )
                    }
            )

            // Top & Bottom Scrims
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                        )
                    )
            )

            // Top Progress Segments + Author Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    activeGroup.stories.forEachIndexed { idx, _ ->
                        val fraction = when {
                            idx < safeSlideIdx -> 1f
                            idx == safeSlideIdx -> slideProgress
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.32f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fraction)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                onOpenUserProfile(activeGroup.userId)
                            }
                    ) {
                        LuminaAvatar(
                            avatarData = activeGroup.avatarBase64,
                            displayName = activeGroup.displayName,
                            size = 38.dp,
                            showBorderRing = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeGroup.displayName,
                                color = Color.White,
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
                                    text = "@${activeGroup.username}",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "•",
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 11.sp
                                )
                                PostElapsedTimeText(
                                    timestamp = activeStory.createdAt,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isOwnStory) {
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("delete_story_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete story",
                                    tint = Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_story_viewer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close story",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Bottom Location Tag, Expandable Caption, and Viewers Count
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeStory.locationTag.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                LocationHelper.openLocationInMaps(context, activeStory.locationTag)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "Find location on map",
                                tint = LuminaCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = activeStory.locationTag,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (activeStory.caption.isNotBlank()) {
                    ExpandableCaptionAndHashtags(
                        caption = activeStory.caption,
                        hashtags = emptyList(),
                        collapsedMaxLines = 2,
                        textColor = Color.White,
                        accentColor = LuminaCyan,
                        testTagPrefix = "story_caption"
                    )
                }

                if (isOwnStory) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showViewersSheet = true }
                            .testTag("story_viewers_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = "Story viewers",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${storyViews.size} ${if (storyViews.size == 1) "view" else "views"}",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && isOwnStory) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colorScheme.surface,
            title = { Text("Delete story?", fontWeight = FontWeight.Bold) },
            text = { Text("This story will be permanently removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        val idToDelete = activeStory.id
                        onDeleteStory(idToDelete)
                        if (activeGroup.stories.size <= 1) {
                            onDismiss()
                        } else {
                            currentSlideIdx = (safeSlideIdx - 1).coerceAtLeast(0)
                        }
                    }
                ) {
                    Text("Delete", color = colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showViewersSheet && isOwnStory) {
        ModalBottomSheet(
            onDismissRequest = { showViewersSheet = false },
            containerColor = colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Viewers (${storyViews.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.4f))
                if (storyViews.isEmpty()) {
                    Text(
                        text = "No views yet.",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(storyViews, key = { it.id.ifBlank { it.viewerUserId } }) { viewer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showViewersSheet = false
                                        onDismiss()
                                        onOpenUserProfile(viewer.viewerUserId)
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LuminaAvatar(
                                    avatarData = viewer.viewerAvatarBase64,
                                    displayName = viewer.viewerDisplayName.ifBlank { viewer.viewerUsername },
                                    size = 40.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = viewer.viewerDisplayName.ifBlank { viewer.viewerUsername },
                                        color = colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${viewer.viewerUsername}",
                                        color = colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                PostElapsedTimeText(
                                    timestamp = viewer.viewedAt,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
