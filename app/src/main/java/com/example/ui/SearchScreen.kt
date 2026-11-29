package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FollowRelation
import com.example.data.UiState
import com.example.data.UserProfile

private enum class SearchUserFilter(val label: String) {
    TO_FOLLOW("Suggested"),
    FOLLOWING("Following")
}

/**
 * Search Screen (Tab 2: Search):
 * - Queries the Firebase Firestore `/users` collection in real time by `username` or `displayName`.
 * - Pure Device Light/Dark Material 3 theme with zero vertical text wrapping.
 * - Supports instant debounced Firebase querying, keyboard Search trigger, recent searches,
 *   filter chips, direct Follow/Unfollow, quick Message, and tapping to open any account profile.
 */
@Composable
fun SearchScreen(
    currentProfile: UserProfile,
    registeredUsersState: UiState<List<UserProfile>>,
    allFollows: List<FollowRelation>,
    viewModel: LuminaViewModel? = null,
    onOpenUserProfile: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onMessageUser: ((UserProfile) -> Unit)? = null,
    onBackToHome: () -> Unit
) {
    BackHandler { onBackToHome() }

    val colorScheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    var localSearchQuery by remember { mutableStateOf("") }
    val vmSearchQuery = viewModel?.searchQuery?.collectAsState()?.value
    val searchQuery = vmSearchQuery ?: localSearchQuery

    var selectedFilter by remember { mutableStateOf(SearchUserFilter.TO_FOLLOW) }

    val isSearchingFirestore = viewModel?.isSearchingUsers?.collectAsState()?.value ?: false
    val firestoreSearchedUsers = viewModel?.firestoreSearchResults?.collectAsState()?.value
    val userSearchError = viewModel?.userSearchError?.collectAsState()?.value
    val recentSearches = viewModel?.recentSearches?.collectAsState()?.value.orEmpty()

    val updateSearchQuery: (String, Boolean) -> Unit = { newValue, immediate ->
        localSearchQuery = newValue
        viewModel?.queryFirestoreUsers(newValue, immediate = immediate)
    }

    val followedIds = remember(allFollows, currentProfile.userId) {
        allFollows
            .filter { it.followerId == currentProfile.userId }
            .map { it.followingId }
            .toSet()
    }
    val followerCountsByUserId = remember(allFollows) {
        allFollows.groupingBy { it.followingId }.eachCount()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .testTag("search_screen_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            // Header & Search Input Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Search",
                        color = colorScheme.onBackground,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (isSearchingFirestore) {
                        CircularProgressIndicator(
                            color = colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(20.dp)
                                .testTag("search_loading_indicator")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { newValue ->
                        updateSearchQuery(newValue, false)
                    },
                    placeholder = {
                        Text(
                            text = "Search users by name or @username",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search accounts",
                            tint = colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { updateSearchQuery("", true) },
                                modifier = Modifier.testTag("clear_user_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear Search",
                                    tint = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (searchQuery.isNotBlank()) {
                                viewModel?.recordRecentSearch(searchQuery)
                                updateSearchQuery(searchQuery, true)
                            }
                            focusManager.clearFocus()
                        }
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_search_input")
                )

                AnimatedVisibility(visible = isSearchingFirestore) {
                    LinearProgressIndicator(
                        color = colorScheme.primary,
                        trackColor = colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }

                // Inline Firebase Search Error Banner with Retry
                AnimatedVisibility(visible = !userSearchError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .testTag("search_error_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = userSearchError.orEmpty(),
                                    color = colorScheme.onErrorContainer,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { updateSearchQuery(searchQuery, true) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry search",
                                    tint = colorScheme.onErrorContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Retry",
                                    color = colorScheme.onErrorContainer,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Filter Chips: Suggested | Following (hidden while actively searching all users)
                AnimatedVisibility(visible = searchQuery.isBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SearchUserFilter.entries.forEach { filter ->
                            val isSelected = selectedFilter == filter
                            val chipIcon = when (filter) {
                                SearchUserFilter.TO_FOLLOW -> Icons.Rounded.AutoAwesome
                                SearchUserFilter.FOLLOWING -> Icons.Rounded.PeopleAlt
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedFilter = filter },
                                leadingIcon = {
                                    Icon(
                                        imageVector = chipIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = filter.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colorScheme.primary,
                                    selectedLabelColor = colorScheme.onPrimary,
                                    selectedLeadingIconColor = colorScheme.onPrimary,
                                    containerColor = colorScheme.surfaceVariant,
                                    labelColor = colorScheme.onSurface,
                                    iconColor = colorScheme.primary
                                ),
                                modifier = Modifier.testTag("search_filter_chip_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            when (registeredUsersState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Loading...",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = registeredUsersState.message,
                            color = colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is UiState.Success -> {
                    val trimmedQuery = searchQuery.trim().removePrefix("@").lowercase()

                    val matchingUsers = remember(
                        registeredUsersState.data,
                        firestoreSearchedUsers,
                        trimmedQuery,
                        selectedFilter,
                        followedIds,
                        currentProfile.userId
                    ) {
                        val mergedById = linkedMapOf<String, UserProfile>()
                        // Prioritize fresh direct Firestore query matches when a query is active
                        firestoreSearchedUsers.orEmpty().forEach { user ->
                            if (user.username.isNotBlank() || user.displayName.isNotBlank()) {
                                mergedById[user.userId] = user
                            }
                        }
                        registeredUsersState.data.forEach { user ->
                            if (user.username.isNotBlank() || user.displayName.isNotBlank()) {
                                mergedById[user.userId] = user
                            }
                        }

                        val baseList = mergedById.values.filter { user ->
                            if (trimmedQuery.isBlank()) {
                                true
                            } else {
                                user.username.lowercase().contains(trimmedQuery) ||
                                    user.displayName.lowercase().contains(trimmedQuery)
                            }
                        }

                        val filteredByTab = if (trimmedQuery.isNotBlank()) {
                            // When searching, match across all registered users regardless of filter tab
                            baseList
                        } else {
                            when (selectedFilter) {
                                SearchUserFilter.TO_FOLLOW -> baseList.filter {
                                    it.userId != currentProfile.userId && it.userId !in followedIds
                                }
                                SearchUserFilter.FOLLOWING -> baseList.filter {
                                    it.userId in followedIds
                                }
                            }
                        }

                        filteredByTab.sortedWith(
                            compareByDescending<UserProfile> {
                                trimmedQuery.isNotBlank() && it.username.lowercase() == trimmedQuery
                            }
                                .thenByDescending {
                                    trimmedQuery.isNotBlank() && it.username.lowercase().startsWith(trimmedQuery)
                                }
                                .thenByDescending {
                                    trimmedQuery.isNotBlank() && it.displayName.lowercase() == trimmedQuery
                                }
                                .thenByDescending {
                                    trimmedQuery.isNotBlank() && it.displayName.lowercase().startsWith(trimmedQuery)
                                }
                                .thenBy { it.userId == currentProfile.userId }
                                .thenBy { it.username.lowercase() }
                        )
                    }

                    // Live Search Summary Strip
                    if (trimmedQuery.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isSearchingFirestore) {
                                    "Searching..."
                                } else {
                                    "${matchingUsers.size} ${if (matchingUsers.size == 1) "result" else "results"}"
                                },
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("search_results_count_label")
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    val showRecentSearchesSection = recentSearches.isNotEmpty() && searchQuery.isBlank()

                    if (matchingUsers.isEmpty() && !showRecentSearchesSection) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            NoUsersFoundEmptyState(
                                title = "No users found",
                                subtitle = when {
                                    trimmedQuery.isNotBlank() ->
                                        "No results for \"$searchQuery\"."
                                    selectedFilter == SearchUserFilter.FOLLOWING ->
                                        "Follow people to see them here."
                                    else ->
                                        "No suggestions right now. Use the search bar to find people."
                                },
                                icon = Icons.Rounded.PersonSearch,
                                primaryButtonText = when {
                                    searchQuery.isNotBlank() -> "Clear"
                                    selectedFilter == SearchUserFilter.FOLLOWING -> "View Suggested"
                                    selectedFilter == SearchUserFilter.TO_FOLLOW && followedIds.isNotEmpty() -> "View Following"
                                    else -> null
                                },
                                onPrimaryClick = when {
                                    searchQuery.isNotBlank() -> {
                                        { updateSearchQuery("", true) }
                                    }
                                    selectedFilter == SearchUserFilter.FOLLOWING -> {
                                        { selectedFilter = SearchUserFilter.TO_FOLLOW }
                                    }
                                    selectedFilter == SearchUserFilter.TO_FOLLOW && followedIds.isNotEmpty() -> {
                                        { selectedFilter = SearchUserFilter.FOLLOWING }
                                    }
                                    else -> null
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("search_results_list"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 114.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (showRecentSearchesSection) {
                                item(
                                    key = "recent_searches_card",
                                    contentType = "recent_searches"
                                ) {
                                    RecentSearchesListCard(
                                        recentSearches = recentSearches,
                                        onSelectQuery = { term ->
                                            viewModel?.recordRecentSearch(term)
                                            updateSearchQuery(term, true)
                                            focusManager.clearFocus()
                                        },
                                        onFillQuery = { term ->
                                            updateSearchQuery(term, false)
                                        },
                                        onRemoveQuery = { term ->
                                            viewModel?.removeRecentSearch(term)
                                        },
                                        onClearAll = {
                                            viewModel?.clearSearchHistory()
                                        }
                                    )
                                }

                                if (matchingUsers.isNotEmpty()) {
                                    item(
                                        key = "people_section_header",
                                        contentType = "section_header"
                                    ) {
                                        Text(
                                            text = selectedFilter.label,
                                            color = colorScheme.onSurfaceVariant,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (matchingUsers.isEmpty()) {
                                item(
                                    key = "empty_users_below_recents",
                                    contentType = "empty_state"
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 28.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        NoUsersFoundEmptyState(
                                            title = "No users found",
                                            subtitle = when (selectedFilter) {
                                                SearchUserFilter.FOLLOWING ->
                                                    "Follow people to see them here."
                                                SearchUserFilter.TO_FOLLOW ->
                                                    "No suggestions right now. Use the search bar to find people."
                                            },
                                            icon = Icons.Rounded.PersonSearch,
                                            primaryButtonText = when {
                                                selectedFilter == SearchUserFilter.FOLLOWING -> "View Suggested"
                                                followedIds.isNotEmpty() -> "View Following"
                                                else -> null
                                            },
                                            onPrimaryClick = when {
                                                selectedFilter == SearchUserFilter.FOLLOWING -> {
                                                    { selectedFilter = SearchUserFilter.TO_FOLLOW }
                                                }
                                                followedIds.isNotEmpty() -> {
                                                    { selectedFilter = SearchUserFilter.FOLLOWING }
                                                }
                                                else -> null
                                            }
                                        )
                                    }
                                }
                            } else {
                                items(
                                    items = matchingUsers,
                                    key = { it.userId },
                                    contentType = { "user_row" }
                                ) { user ->
                                    val isSelf = user.userId == currentProfile.userId
                                    val isFollowing = user.userId in followedIds
                                    val followerCount = followerCountsByUserId[user.userId] ?: 0

                                    SearchUserResultCard(
                                        user = user,
                                        isSelf = isSelf,
                                        isFollowing = isFollowing,
                                        followerCount = followerCount,
                                        onOpenProfile = {
                                            if (searchQuery.isNotBlank()) {
                                                viewModel?.recordRecentSearch(searchQuery)
                                            }
                                            onOpenUserProfile(user.userId)
                                        },
                                        onToggleFollow = {
                                            if (searchQuery.isNotBlank()) {
                                                viewModel?.recordRecentSearch(searchQuery)
                                            }
                                            onToggleFollow(user.userId)
                                        },
                                        onMessageUser = if (!isSelf && onMessageUser != null) {
                                            {
                                                if (searchQuery.isNotBlank()) {
                                                    viewModel?.recordRecentSearch(searchQuery)
                                                }
                                                onMessageUser(user)
                                            }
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
        }
    }
}

@Composable
private fun SearchUserResultCard(
    user: UserProfile,
    isSelf: Boolean,
    isFollowing: Boolean,
    followerCount: Int,
    onOpenProfile: () -> Unit,
    onToggleFollow: () -> Unit,
    onMessageUser: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val displayHandle = user.username.ifBlank { "user" }
    val displayName = user.displayName.ifBlank { displayHandle }

    var optimisticFollowing by remember(user.userId, isFollowing) { mutableStateOf<Boolean?>(null) }
    val effectiveFollowing = optimisticFollowing ?: isFollowing
    val effectiveFollowerCount = remember(followerCount, isFollowing, effectiveFollowing) {
        when {
            effectiveFollowing && !isFollowing -> followerCount + 1
            !effectiveFollowing && isFollowing -> (followerCount - 1).coerceAtLeast(0)
            else -> followerCount
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenProfile)
            .testTag("search_user_row_$displayHandle")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LuminaAvatar(
                avatarData = user.avatarBase64,
                displayName = displayName,
                size = 50.dp,
                showBorderRing = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = displayName,
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isSelf) {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.primary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "You",
                                color = colorScheme.primary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "@$displayHandle • ${formatCompactCount(effectiveFollowerCount)} ${if (effectiveFollowerCount == 1) "follower" else "followers"}",
                    color = colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (user.bio.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = user.bio,
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isSelf) {
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onMessageUser != null) {
                        IconButton(
                            onClick = onMessageUser,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant)
                                .testTag("search_message_button_$displayHandle")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Message @$displayHandle",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            optimisticFollowing = !effectiveFollowing
                            onToggleFollow()
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (effectiveFollowing) colorScheme.surfaceVariant else colorScheme.primary,
                            contentColor = if (effectiveFollowing) colorScheme.onSurface else colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("search_follow_button_$displayHandle")
                    ) {
                        Icon(
                            imageVector = if (effectiveFollowing) Icons.Rounded.Check else Icons.Rounded.PersonAddAlt1,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (effectiveFollowing) "Following" else "Follow",
                            fontSize = 12.sp,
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

@Composable
private fun RecentSearchesListCard(
    recentSearches: List<String>,
    onSelectQuery: (String) -> Unit,
    onFillQuery: (String) -> Unit,
    onRemoveQuery: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recent_searches_section")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Searches",
                color = colorScheme.onBackground,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            TextButton(
                onClick = onClearAll,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("clear_all_recent_searches_button")
            ) {
                Text(
                    text = "Clear all",
                    color = colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
                .testTag("recent_searches_list")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                recentSearches.forEachIndexed { index, term ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { onSelectQuery(term) }
                            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                            .testTag("recent_search_row_$term"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = term,
                            color = colorScheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(
                            onClick = { onFillQuery(term) },
                            modifier = Modifier.testTag("fill_recent_search_$term")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NorthWest,
                                contentDescription = "Insert $term into search bar",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { onRemoveQuery(term) },
                            modifier = Modifier.testTag("remove_recent_search_$term")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove $term from recent searches",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (index < recentSearches.lastIndex) {
                        HorizontalDivider(
                            color = colorScheme.outline.copy(alpha = 0.5f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }
        }
    }
}
