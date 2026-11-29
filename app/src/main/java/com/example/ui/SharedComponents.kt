package com.example.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.example.R
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.CollaborationRequest
import com.example.data.FoundPlace
import com.example.data.ImageUtils
import com.example.data.LocationHelper
import com.example.data.Post
import com.example.ui.theme.LuminaBlue
import com.example.ui.theme.LuminaEmerald
import com.example.ui.theme.LuminaRedBadge
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class MainTab {
    HOME,
    SEARCH,
    UPLOAD,
    MESSAGES,
    PROFILE
}

/**
 * Official in-app brand logo matching the adaptive launcher icon.
 */
@Composable
fun LuminaBrandLogo(
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.ic_brand_logo),
        contentDescription = "App logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .testTag("app_brand_logo")
    )
}

/**
 * Clean native circular icon button adapting cleanly to Light (white) and Dark themes.
 */
@Composable
fun GlassCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    badgeCount: Int = 0
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colorScheme.surfaceVariant)
            .border(1.dp, colorScheme.outline.copy(alpha = 0.7f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colorScheme.onSurface,
            modifier = Modifier.size(size * 0.52f)
        )
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-3).dp, y = 3.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(LuminaRedBadge),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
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

/**
 * Lightweight animated shimmer placeholder for lazy-loaded images.
 */
@Composable
private fun LuminaImageShimmerPlaceholder(
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "luminaShimmer")
    val shimmerAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 780, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )
    Box(
        modifier = modifier.background(colorScheme.surfaceVariant.copy(alpha = shimmerAlpha))
    )
}

/**
 * Polished User Profile Picture Component.
 * Supports both remote HTTPS URLs (lazy-loaded via Coil's Memory & Disk Cache) and Base64 images
 * backed by an in-memory LRU cache, with crisp initial fallback.
 */
@Composable
fun LuminaAvatar(
    avatarData: String,
    displayName: String,
    size: Dp = 48.dp,
    showBorderRing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val trimmed = remember(avatarData) { avatarData.trim() }
    val isRemoteUrl = trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true)

    val cachedImmediately = remember(trimmed, isRemoteUrl) {
        if (isRemoteUrl) null else ImageUtils.getCachedImageBitmap(trimmed)
    }
    val decodedImageBitmap by produceState<ImageBitmap?>(
        initialValue = cachedImmediately,
        key1 = trimmed,
        key2 = isRemoteUrl
    ) {
        if (!isRemoteUrl && value == null && trimmed.isNotBlank()) {
            value = ImageUtils.decodeBase64ToImageBitmapCached(trimmed)
        }
    }

    val ringBrush = remember(colorScheme.primary, colorScheme.secondary) {
        Brush.linearGradient(
            colors = listOf(colorScheme.primary, colorScheme.secondary)
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showBorderRing) {
                    Modifier
                        .border(2.dp, ringBrush, CircleShape)
                        .padding(2.5.dp)
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(colorScheme.surfaceVariant)
            .border(1.dp, colorScheme.outline.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (isRemoteUrl) {
            val context = LocalContext.current
            val request = remember(trimmed, context) {
                ImageRequest.Builder(context)
                    .data(trimmed)
                    .memoryCacheKey(trimmed)
                    .diskCacheKey(trimmed)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .precision(Precision.INEXACT)
                    .crossfade(160)
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = "Profile picture of $displayName",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = { LuminaImageShimmerPlaceholder(Modifier.fillMaxSize()) }
            )
        } else {
            val img = decodedImageBitmap
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = "Profile picture of $displayName",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                val initial = displayName.trim().removePrefix("@").firstOrNull()?.uppercase() ?: ""
                if (initial.isNotBlank()) {
                    Text(
                        text = initial,
                        color = colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * 0.38f).sp,
                        maxLines = 1,
                        softWrap = false
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PersonOutline,
                        contentDescription = "Default Avatar",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(size * 0.52f)
                    )
                }
            }
        }
    }
}

/**
 * Lazy-Loaded Photo Renderer.
 * - Remote Firebase Storage HTTPS URLs load lazily via Coil's singleton MemoryCache + DiskCache
 *   with explicit cache keys, INEXACT precision sizing, and smooth crossfade.
 * - Firestore Base64 images decode asynchronously on Dispatchers.Default with an in-memory LRU cache.
 */
@Composable
fun LuminaPhotoImage(
    imageData: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val colorScheme = MaterialTheme.colorScheme
    val trimmed = remember(imageData) { imageData.trim() }
    val isRemoteUrl = trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true)

    if (isRemoteUrl) {
        val context = LocalContext.current
        val request = remember(trimmed, context) {
            ImageRequest.Builder(context)
                .data(trimmed)
                .memoryCacheKey(trimmed)
                .diskCacheKey(trimmed)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .precision(Precision.INEXACT)
                .crossfade(180)
                .build()
        }
        SubcomposeAsyncImage(
            model = request,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            loading = {
                LuminaImageShimmerPlaceholder(modifier = Modifier.fillMaxSize())
            },
            error = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Image unavailable",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        )
        return
    }

    val cachedImmediately = remember(trimmed) {
        ImageUtils.getCachedImageBitmap(trimmed)
    }
    val decodedImageBitmap by produceState<ImageBitmap?>(
        initialValue = cachedImmediately,
        key1 = trimmed
    ) {
        if (value == null && trimmed.isNotBlank()) {
            value = ImageUtils.decodeBase64ToImageBitmapCached(trimmed)
        }
    }

    val img = decodedImageBitmap
    if (img != null) {
        Image(
            bitmap = img,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else if (trimmed.isNotBlank()) {
        LuminaImageShimmerPlaceholder(modifier = modifier)
    } else {
        Box(
            modifier = modifier.background(colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Image unavailable",
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Clean 5-Tab Bottom Navigation Bar following Device Light/Dark Theme with single-line labels.
 */
@Composable
fun LuminaBottomNavigationBar(
    currentTab: MainTab,
    unreadMessagesCount: Int,
    onSelectTab: (MainTab) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp),
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 0.8.dp,
                        color = colorScheme.outline.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavTabItem(
                        selected = currentTab == MainTab.HOME,
                        label = "Home",
                        icon = if (currentTab == MainTab.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
                        testTag = "nav_home_button",
                        onClick = { onSelectTab(MainTab.HOME) }
                    )

                    NavTabItem(
                        selected = currentTab == MainTab.SEARCH,
                        label = "Search",
                        icon = if (currentTab == MainTab.SEARCH) Icons.Rounded.Search else Icons.Outlined.Search,
                        testTag = "nav_search_button",
                        onClick = { onSelectTab(MainTab.SEARCH) }
                    )

                    Spacer(modifier = Modifier.width(60.dp))

                    NavTabItem(
                        selected = currentTab == MainTab.MESSAGES,
                        label = "Chat",
                        icon = if (currentTab == MainTab.MESSAGES) Icons.Rounded.ChatBubble else Icons.Rounded.ChatBubbleOutline,
                        testTag = "nav_messages_button",
                        unreadCount = unreadMessagesCount,
                        onClick = { onSelectTab(MainTab.MESSAGES) }
                    )

                    NavTabItem(
                        selected = currentTab == MainTab.PROFILE,
                        label = "Profile",
                        icon = if (currentTab == MainTab.PROFILE) Icons.Rounded.Person else Icons.Rounded.PersonOutline,
                        testTag = "nav_profile_button",
                        onClick = { onSelectTab(MainTab.PROFILE) }
                    )
                }
            }
        }

        val uploadScale by animateFloatAsState(
            targetValue = if (currentTab == MainTab.UPLOAD) 1.08f else 1.0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "uploadScale"
        )

        val uploadBrush = remember(colorScheme.primary, colorScheme.secondary) {
            Brush.linearGradient(
                colors = listOf(colorScheme.primary, colorScheme.secondary)
            )
        }

        Box(
            modifier = Modifier
                .offset(y = (-18).dp)
                .size(64.dp)
                .clip(CircleShape)
                .background(colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .scale(uploadScale)
                    .size(52.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = colorScheme.primary,
                        spotColor = colorScheme.primary
                    )
                    .clip(CircleShape)
                    .background(uploadBrush)
                    .clickable { onSelectTab(MainTab.UPLOAD) }
                    .testTag("nav_upload_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Create Post",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

@Composable
private fun NavTabItem(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    testTag: String,
    unreadCount: Int = 0,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val tint by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
        label = "navTint"
    )
    val pillBg by animateColorAsState(
        targetValue = if (selected) colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
        label = "navPillBg"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "navIconScale"
    )
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(pillBg)
                .padding(horizontal = 12.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier
                    .size(22.dp)
                    .scale(iconScale)
            )
            if (unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-2).dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(LuminaRedBadge)
                        .border(1.dp, colorScheme.surface, CircleShape)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.5.sp,
            color = tint,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

fun formatRelativeTimestamp(
    timestamp: Timestamp?,
    nowMillis: Long = System.currentTimeMillis()
): String {
    val date = timestamp?.toDate() ?: return "Just now"
    val diffMillis = (nowMillis - date.time).coerceAtLeast(0L)
    val seconds = diffMillis / 1_000L
    val minutes = seconds / 60L
    val hours = minutes / 60L
    val days = hours / 24L
    val weeks = days / 7L

    return when {
        seconds < 45 -> "Just now"
        minutes < 1 -> "${seconds}s ago"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days < 7 -> "${days}d ago"
        weeks < 4 -> "${weeks}w ago"
        else -> {
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val postCal = Calendar.getInstance().apply { time = date }
            val pattern = if (nowCal.get(Calendar.YEAR) == postCal.get(Calendar.YEAR)) {
                "MMM d"
            } else {
                "MMM d, yyyy"
            }
            SimpleDateFormat(pattern, Locale.getDefault()).format(date)
        }
    }
}

fun formatExactPostDate(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return ""
    return SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(date)
}

@Composable
fun PostElapsedTimeText(
    timestamp: Timestamp?,
    modifier: Modifier = Modifier,
    prefix: String = "",
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontSize: TextUnit = 11.sp,
    fontWeight: FontWeight = FontWeight.Medium
) {
    val formatted = remember(timestamp) {
        formatRelativeTimestamp(timestamp)
    }
    Text(
        text = if (prefix.isNotEmpty()) "$prefix$formatted" else formatted,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun PostElapsedTimeBadge(
    timestamp: Timestamp?,
    modifier: Modifier = Modifier,
    showIcon: Boolean = true,
    showExactDate: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    fontSize: TextUnit = 11.sp
) {
    val elapsedText = remember(timestamp) {
        formatRelativeTimestamp(timestamp)
    }
    val exactDateText = remember(timestamp, showExactDate) {
        if (showExactDate) formatExactPostDate(timestamp) else ""
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (showIcon) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = if (showExactDate && exactDateText.isNotBlank()) {
                "$elapsedText • $exactDateText"
            } else {
                elapsedText
            },
            color = textColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Reusable expandable caption and hashtags block:
 * - Short captions & small hashtag sets render directly without extra buttons.
 * - Long captions (overflowing [collapsedMaxLines]) or hashtag lists longer than [collapsedHashtagLimit]
 *   truncate cleanly with a smooth spring-animated "More" / "Less" toggle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpandableCaptionAndHashtags(
    caption: String,
    hashtags: List<String>,
    modifier: Modifier = Modifier,
    authorPrefix: String? = null,
    collapsedMaxLines: Int = 2,
    collapsedHashtagLimit: Int = 3,
    compact: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
    accentColor: Color = MaterialTheme.colorScheme.primary,
    testTagPrefix: String = "caption"
) {
    val colorScheme = MaterialTheme.colorScheme
    val cleanCaption = remember(caption) { caption.trim() }
    if (cleanCaption.isBlank() && hashtags.isEmpty()) return

    var isExpanded by remember(cleanCaption, hashtags) { mutableStateOf(false) }
    var captionDidOverflow by remember(cleanCaption) { mutableStateOf(false) }

    val hasExtraHashtags = hashtags.size > collapsedHashtagLimit
    val needsToggle = captionDidOverflow || hasExtraHashtags

    val fontSize = if (compact) 12.5.sp else 13.5.sp
    val lineHeight = if (compact) 18.sp else 20.sp
    val chipFontSize = if (compact) 10.5.sp else 12.sp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        if (cleanCaption.isNotBlank()) {
            val annotatedText = remember(cleanCaption, authorPrefix, textColor, colorScheme.onSurface) {
                buildAnnotatedString {
                    if (!authorPrefix.isNullOrBlank()) {
                        withStyle(
                            SpanStyle(
                                color = colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        ) {
                            append("@$authorPrefix  ")
                        }
                    }
                    withStyle(SpanStyle(color = textColor)) {
                        append(cleanCaption)
                    }
                }
            }

            Text(
                text = annotatedText,
                fontSize = fontSize,
                lineHeight = lineHeight,
                maxLines = if (isExpanded) Int.MAX_VALUE else collapsedMaxLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layoutResult ->
                    if (!isExpanded && layoutResult.hasVisualOverflow) {
                        captionDidOverflow = true
                    }
                }
            )
        }

        if (hashtags.isNotEmpty()) {
            val visibleTags = if (isExpanded) hashtags else hashtags.take(collapsedHashtagLimit)
            val remainingCount = (hashtags.size - visibleTags.size).coerceAtLeast(0)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
            ) {
                visibleTags.forEach { hashtag ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.11f)
                    ) {
                        Text(
                            text = hashtag,
                            color = accentColor,
                            fontSize = chipFontSize,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(
                                horizontal = if (compact) 8.dp else 10.dp,
                                vertical = if (compact) 3.dp else 4.dp
                            )
                        )
                    }
                }
                if (!isExpanded && remainingCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { isExpanded = true }
                    ) {
                        Text(
                            text = "+$remainingCount more",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = chipFontSize,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(
                                horizontal = if (compact) 8.dp else 10.dp,
                                vertical = if (compact) 3.dp else 4.dp
                            )
                        )
                    }
                }
            }
        }

        if (needsToggle) {
            Text(
                text = if (isExpanded) "Less" else "More",
                color = accentColor,
                fontSize = if (compact) 11.5.sp else 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { isExpanded = !isExpanded }
                    .padding(horizontal = 2.dp, vertical = 2.dp)
                    .testTag("${testTagPrefix}_expand_toggle")
            )
        }
    }
}

/**
 * Interactive Bottom Sheet for finding & picking a real location:
 * - "Use Current Location" (requests runtime FINE/COARSE location permission and reverse-geocodes via Android LocationManager)
 * - Live place search via Android Geocoder (LocationHelper.searchPlaces)
 * - Quick custom location confirmation
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindLocationBottomSheet(
    initialLocation: String = "",
    onDismiss: () -> Unit,
    onLocationSelected: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var query by remember { mutableStateOf(initialLocation) }
    var searchResults by remember { mutableStateOf<List<FoundPlace>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var isDetectingGps by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }

    val detectCurrentLocation: () -> Unit = {
        isDetectingGps = true
        statusError = null
        scope.launch {
            val result = LocationHelper.detectCurrentLocationName(context)
            isDetectingGps = false
            result.fold(
                onSuccess = { label ->
                    onLocationSelected(label)
                    onDismiss()
                },
                onFailure = { err ->
                    statusError = err.localizedMessage ?: "Could not detect current location."
                }
            )
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            detectCurrentLocation()
        } else {
            statusError = "Location permission denied. You can still search or type a place below."
        }
    }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(320L)
        val found = LocationHelper.searchPlaces(context, trimmed)
        searchResults = found
        isSearching = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("find_location_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "Find Location",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close location finder",
                        tint = colorScheme.onSurfaceVariant
                    )
                }
            }

            // Use Current GPS Location Button
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colorScheme.primary.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !isDetectingGps) {
                        if (LocationHelper.hasLocationPermission(context)) {
                            detectCurrentLocation()
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    }
                    .testTag("use_current_location_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isDetectingGps) {
                        CircularProgressIndicator(
                            color = colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Use current location",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDetectingGps) "Finding your location..." else "Use Current Location",
                            color = colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Detect your city or nearby area automatically",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }

            // Place Search Bar
            OutlinedTextField(
                value = query,
                onValueChange = { if (it.length <= 120) query = it },
                placeholder = { Text("Search city, landmark, or address...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search place",
                        tint = colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear location search",
                                tint = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        val trimmed = query.trim()
                        if (trimmed.isNotBlank()) {
                            onLocationSelected(trimmed)
                            onDismiss()
                        }
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("find_location_search_input")
            )

            if (!statusError.isNullOrBlank()) {
                Text(
                    text = statusError.orEmpty(),
                    color = colorScheme.error,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Results List
            if (isSearching) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Searching places...",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp
                    )
                }
            } else if (searchResults.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(searchResults, key = { it.fullLabel }) { place ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onLocationSelected(place.fullLabel)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = place.title,
                                        color = colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (place.subtitle.isNotBlank()) {
                                        Text(
                                            text = place.subtitle,
                                            color = colorScheme.onSurfaceVariant,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (query.trim().isNotBlank()) {
                Button(
                    onClick = {
                        onLocationSelected(query.trim())
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("confirm_location_button")
                ) {
                    Text(
                        text = "Use \"${query.trim().take(28)}\"",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

fun formatCompactCount(count: Int): String {
    return when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000f)
        count >= 1_000 -> String.format(Locale.US, "%.1fk", count / 1_000f)
        else -> count.coerceAtLeast(0).toString()
    }
}

@Composable
fun FeedCardSkeleton() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(320.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

@Composable
fun NoPostsAvailableEmptyState(
    title: String = "No posts available",
    subtitle: String = "Be the first to capture or upload a photo to share with everyone.",
    icon: ImageVector,
    primaryButtonText: String? = null,
    onPrimaryClick: (() -> Unit)? = null,
    secondaryButtonText: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    showArtwork: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("no_posts_empty_state"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colorScheme.surface)
                .border(1.dp, colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(26.dp))
                .padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showArtwork) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(140.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colorScheme.surfaceVariant),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_empty_canvas_art),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .padding(10.dp)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surface.copy(alpha = 0.92f))
                            .border(1.dp, colorScheme.outline.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )

            if (primaryButtonText != null && onPrimaryClick != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPrimaryClick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("home_empty_action_button")
                    ) {
                        Text(
                            text = primaryButtonText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (secondaryButtonText != null && onSecondaryClick != null) {
                        OutlinedButton(
                            onClick = onSecondaryClick,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("home_empty_secondary_action_button")
                        ) {
                            Text(
                                text = secondaryButtonText,
                                color = colorScheme.onSurface,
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

@Composable
fun NoUsersFoundEmptyState(
    title: String = "No users found",
    subtitle: String,
    icon: ImageVector,
    primaryButtonText: String? = null,
    onPrimaryClick: (() -> Unit)? = null,
    secondaryButtonText: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp)
            .testTag("no_users_empty_state"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(colorScheme.surface)
                .border(1.dp, colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )

            if (primaryButtonText != null && onPrimaryClick != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPrimaryClick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("search_empty_action_button")
                    ) {
                        Text(
                            text = primaryButtonText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (secondaryButtonText != null && onSecondaryClick != null) {
                        OutlinedButton(
                            onClick = onSecondaryClick,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("search_empty_secondary_action_button")
                        ) {
                            Text(
                                text = secondaryButtonText,
                                color = colorScheme.onSurface,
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

private val REPORT_REASON_OPTIONS = listOf(
    "Inappropriate or offensive content",
    "Spam, scam, or misleading information",
    "Harassment, bullying, or hate speech",
    "Violence or dangerous behavior",
    "Intellectual property or copyright violation",
    "Other community guideline violation"
)

/**
 * Post options overflow menu button containing a prominent Report Flag action
 * (submits content violation reports to Firestore /reports) alongside Share, Copy Link, Save, and Delete.
 */
@Composable
fun PostOptionsMenuButton(
    postId: String,
    isOwnPost: Boolean,
    isSaved: Boolean,
    isReported: Boolean,
    compact: Boolean = false,
    onSharePost: () -> Unit,
    onCopyLink: () -> Unit,
    onToggleSave: () -> Unit,
    onReportPost: () -> Unit,
    onDeletePost: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    var menuExpanded by remember(postId) { mutableStateOf(false) }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(if (compact) 30.dp else 38.dp)
                .clip(CircleShape)
                .clickable { menuExpanded = true }
                .testTag("post_options_menu_button_$postId"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Post options",
                tint = if (isReported) LuminaRedBadge else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(if (compact) 18.dp else 21.dp)
            )
            if (isReported) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = if (compact) 4.dp else 7.dp, end = if (compact) 4.dp else 7.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(LuminaRedBadge)
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("post_options_dropdown_$postId")
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isReported) "Update Report" else "Report Post",
                        color = LuminaRedBadge,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isReported) Icons.Rounded.Flag else Icons.Outlined.Flag,
                        contentDescription = if (isReported) "Post reported" else "Report post",
                        tint = LuminaRedBadge,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onReportPost()
                },
                modifier = Modifier.testTag("post_options_report_item_$postId")
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Share Post",
                        color = colorScheme.onSurface,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onSharePost()
                },
                modifier = Modifier.testTag("post_options_share_item_$postId")
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Copy Post Link",
                        color = colorScheme.onSurface,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onCopyLink()
                },
                modifier = Modifier.testTag("post_options_copy_link_item_$postId")
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isSaved) "Remove from Saved" else "Save Post",
                        color = colorScheme.onSurface,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        tint = if (isSaved) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onToggleSave()
                },
                modifier = Modifier.testTag("post_options_save_item_$postId")
            )

            if (isOwnPost && onDeletePost != null) {
                HorizontalDivider(
                    color = colorScheme.outlineVariant.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Delete Post",
                            color = colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onDeletePost()
                    },
                    modifier = Modifier.testTag("post_options_delete_item_$postId")
                )
            }
        }
    }
}

@Composable
fun PostReportButton(
    postId: String,
    isReported: Boolean,
    showLabel: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val activeTint = if (isReported) LuminaRedBadge else colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (isReported) LuminaRedBadge.copy(alpha = 0.14f) else colorScheme.surfaceVariant
            )
            .border(
                width = 0.8.dp,
                color = if (isReported) LuminaRedBadge.copy(alpha = 0.5f) else colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (showLabel) 10.dp else 9.dp, vertical = 7.dp)
            .testTag("report_post_button_$postId")
    ) {
        Icon(
            imageVector = if (isReported) Icons.Filled.Flag else Icons.Outlined.Flag,
            contentDescription = if (isReported) "Post Reported" else "Report Post",
            tint = activeTint,
            modifier = Modifier.size(18.dp)
        )
        if (showLabel) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (isReported) "Reported" else "Report",
                color = activeTint,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun ReportPostDialog(
    post: Post,
    alreadyReported: Boolean = false,
    onDismiss: () -> Unit,
    onSubmitReport: (reason: String, details: String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedReason by remember { mutableStateOf(REPORT_REASON_OPTIONS.first()) }
    var additionalDetails by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 500.dp)
                .border(1.dp, colorScheme.outline, RoundedCornerShape(26.dp))
                .testTag("report_post_dialog_${post.id}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(LuminaRedBadge.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Flag,
                                contentDescription = null,
                                tint = LuminaRedBadge,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (alreadyReported) "Update Report" else "Report Post",
                                color = colorScheme.onSurface,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Post by @${post.authorUsername.ifBlank { "user" }}",
                                color = colorScheme.primary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close report dialog",
                            tint = colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Select a reason",
                    color = colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    REPORT_REASON_OPTIONS.forEachIndexed { index, reasonOption ->
                        val isSelected = selectedReason == reasonOption
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) LuminaRedBadge.copy(alpha = 0.12f) else colorScheme.surfaceVariant
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) LuminaRedBadge.copy(alpha = 0.5f) else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedReason = reasonOption }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("report_reason_option_$index"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedReason = reasonOption },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = LuminaRedBadge,
                                    unselectedColor = colorScheme.onSurfaceVariant
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = reasonOption,
                                color = colorScheme.onSurface,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = additionalDetails,
                    onValueChange = { if (it.length <= 500) additionalDetails = it },
                    placeholder = {
                        Text("Additional details (optional)...", fontSize = 13.sp)
                    },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_details_input")
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("cancel_report_button")
                    ) {
                        Text("Cancel", color = colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    }

                    Button(
                        onClick = { onSubmitReport(selectedReason, additionalDetails.trim()) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LuminaRedBadge,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(46.dp)
                            .testTag("submit_report_button")
                    ) {
                        Text(
                            text = if (alreadyReported) "Update" else "Report",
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

/**
 * Real-Time Collaboration & Mention Requests Inbox Dialog.
 * Displays incoming requests with Accept & Decline controls so invited users can join a post!
 */
@Composable
fun CollaborationRequestsDialog(
    incomingRequests: List<CollaborationRequest>,
    onAccept: (CollaborationRequest) -> Unit,
    onDecline: (CollaborationRequest) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .border(1.dp, colorScheme.outline, RoundedCornerShape(26.dp))
                .testTag("collaboration_requests_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GroupAdd,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Requests",
                                color = colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${incomingRequests.count { it.status == "PENDING" }} pending",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = colorScheme.onSurface
                        )
                    }
                }

                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.6f))

                if (incomingRequests.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsNone,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No Requests Yet",
                                color = colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "When someone invites you to collaborate or mentions you on a post, it appears right here.",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(incomingRequests, key = { it.id }) { req ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.clickable {
                                                onDismiss()
                                                onOpenUserProfile(req.fromUserId)
                                            }
                                        ) {
                                            LuminaAvatar(
                                                avatarData = req.fromAvatarBase64,
                                                displayName = req.fromDisplayName.ifBlank { req.fromUsername },
                                                size = 42.dp,
                                                showBorderRing = true
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "@${req.fromUsername.ifBlank { "user" }}",
                                                color = colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (req.requestType == "MENTION") {
                                                    "mentioned you in a post"
                                                } else {
                                                    "invited you to collaborate"
                                                },
                                                color = colorScheme.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (req.postCaption.isNotBlank()) {
                                                Text(
                                                    text = "\"${req.postCaption}\"",
                                                    color = colorScheme.onSurface.copy(alpha = 0.8f),
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        if (req.postImageBase64.isNotBlank()) {
                                            LuminaPhotoImage(
                                                imageData = req.postImageBase64,
                                                contentDescription = "Post preview",
                                                modifier = Modifier
                                                    .size(50.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        }
                                    }

                                    when (req.status) {
                                        "PENDING" -> {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Button(
                                                    onClick = { onAccept(req) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colorScheme.primary,
                                                        contentColor = colorScheme.onPrimary
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(42.dp)
                                                        .testTag("accept_collab_button_${req.id}")
                                                ) {
                                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Accept", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                }

                                                OutlinedButton(
                                                    onClick = { onDecline(req) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(42.dp)
                                                        .testTag("decline_collab_button_${req.id}")
                                                ) {
                                                    Text("Decline", color = colorScheme.onSurface, maxLines = 1, softWrap = false)
                                                }
                                            }
                                        }

                                        "ACCEPTED" -> {
                                            Text(
                                                text = "Accepted",
                                                color = LuminaEmerald,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        else -> {
                                            Text(
                                                text = "Declined",
                                                color = colorScheme.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium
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
}
