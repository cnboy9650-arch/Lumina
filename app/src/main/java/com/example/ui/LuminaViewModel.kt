package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.CollaborationRequest
import com.example.data.Conversation
import com.example.data.FollowRelation
import com.example.data.FollowingEntry
import com.example.data.ImageUtils
import com.example.data.LuminaRepository
import com.example.data.Post
import com.example.data.PostComment
import com.example.data.PostLike
import com.example.data.PostReport
import com.example.data.PushNotificationEvent
import com.example.data.RecentSearchesStore
import com.example.data.SavedPost
import com.example.data.Story
import com.example.data.StoryView
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.notifications.LuminaNotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class UsernameCheckStatus {
    IDLE,
    CHECKING,
    AVAILABLE,
    TAKEN,
    HAS_SPACES,
    INVALID
}

@OptIn(ExperimentalCoroutinesApi::class)
class LuminaViewModel(
    private val repository: LuminaRepository,
    val firebaseAuthUid: String,
    defaultDisplayName: String,
    authIdentifier: String = "",
    authPasswordHash: String = "",
    authFlowType: AuthFlowResultType = AuthFlowResultType.GOOGLE_DIRECT_AUTO,
    private val recentSearchesStore: RecentSearchesStore? = null,
    onAccountAuthError: (String) -> Unit = {}
) : ViewModel() {

    private val _accountUserId = MutableStateFlow<String?>(null)
    val accountUserId: StateFlow<String?> = _accountUserId.asStateFlow()

    val currentUserId: String
        get() = _accountUserId.value ?: firebaseAuthUid

    val profileState: StateFlow<UiState<UserProfile?>> = _accountUserId
        .flatMapLatest { accId ->
            if (accId.isNullOrBlank()) {
                flowOf(UiState.Loading)
            } else {
                repository.observeUserProfile(accId)
                    .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(UiState.Error(rootError.message ?: "Failed to load user profile"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _feedRefreshGeneration = MutableStateFlow(0)
    private val _isRefreshingFeed = MutableStateFlow(false)
    val isRefreshingFeed: StateFlow<Boolean> = _isRefreshingFeed.asStateFlow()
    private val _manualRefreshedPosts = MutableStateFlow<List<Post>?>(null)

    private val livePostsFlow: Flow<UiState<List<Post>>> = _feedRefreshGeneration
        .flatMapLatest {
            repository.observeAllFeedPosts()
                .map<List<Post>, UiState<List<Post>>> { posts ->
                    _manualRefreshedPosts.value = null
                    UiState.Success(posts)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    emit(UiState.Error(rootError.message ?: "Failed to load posts"))
                }
        }

    val postsState: StateFlow<UiState<List<Post>>> = combine(
        livePostsFlow,
        _manualRefreshedPosts
    ) { liveState, manualPosts ->
        if (manualPosts != null) UiState.Success(manualPosts) else liveState
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    fun observeUserPosts(userId: String) = repository.observeUserPosts(userId)
        .map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Failed to load user posts"))
        }

    fun observePostComments(postId: String): Flow<UiState<List<PostComment>>> =
        repository.observePostComments(postId)
            .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: "Failed to load comments"))
            }

    val allLikesState: StateFlow<List<PostLike>> = repository.observeAllPostLikes()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val savedPostsState: StateFlow<List<SavedPost>> = _accountUserId
        .flatMapLatest { accId ->
            if (accId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeUserSavedPosts(accId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val userReportsState: StateFlow<List<PostReport>> = _accountUserId
        .flatMapLatest { accId ->
            if (accId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeUserReports(accId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val allCommentsState: StateFlow<List<PostComment>> = repository.observeAllPostComments()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val allFollowsState: StateFlow<List<FollowRelation>> = repository.observeAllFollows()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    /**
     * Real-time stream of the current user's /users/{userId}/following sub-collection.
     */
    val followingSubCollectionState: StateFlow<List<FollowingEntry>> = _accountUserId
        .flatMapLatest { accId ->
            if (accId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeUserFollowing(accId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val registeredUsersUiState: StateFlow<UiState<List<UserProfile>>> = repository.observeAllRegisteredUsers()
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Failed to load users"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val registeredUsersState: StateFlow<List<UserProfile>> = registeredUsersUiState
        .map { (it as? UiState.Success)?.data.orEmpty() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val collaborationRequestsState: StateFlow<List<CollaborationRequest>> = repository.observeCollaborationRequests()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val activeStoriesState: StateFlow<List<Story>> = repository.observeActiveStories()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _viewedStoryIds = MutableStateFlow<Set<String>>(emptySet())
    val viewedStoryIdsState: StateFlow<Set<String>> = _viewedStoryIds.asStateFlow()

    val incomingNotificationsState: StateFlow<List<PushNotificationEvent>> = _accountUserId
        .flatMapLatest { accId ->
            if (accId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeIncomingNotifications(accId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _fcmTokenState = MutableStateFlow<String?>(null)
    val fcmTokenState: StateFlow<String?> = _fcmTokenState.asStateFlow()

    val conversationsState: StateFlow<UiState<List<Conversation>>> = _accountUserId
        .flatMapLatest { accId ->
            if (accId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeConversations(accId)
                    .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(UiState.Error(rootError.message ?: "Failed to load conversations"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(convId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(UiState.Error(rootError.message ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _usernameStatus = MutableStateFlow(UsernameCheckStatus.IDLE)
    val usernameStatus: StateFlow<UsernameCheckStatus> = _usernameStatus.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _uploadStatusLabel = MutableStateFlow("Preparing image...")
    val uploadStatusLabel: StateFlow<String> = _uploadStatusLabel.asStateFlow()

    private val _uploadError = MutableStateFlow<String?>(null)
    val uploadError: StateFlow<String?> = _uploadError.asStateFlow()

    private val _uploadSuccess = MutableStateFlow(false)
    val uploadSuccess: StateFlow<Boolean> = _uploadSuccess.asStateFlow()

    private val _fallbackRecentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _accountUserId
        .flatMapLatest { accId ->
            val scopeId = accId?.takeIf { it.isNotBlank() } ?: firebaseAuthUid
            if (recentSearchesStore != null && scopeId.isNotBlank()) {
                recentSearchesStore.observeRecentSearches(scopeId)
            } else {
                _fallbackRecentSearches
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchingUsers = MutableStateFlow(false)
    val isSearchingUsers: StateFlow<Boolean> = _isSearchingUsers.asStateFlow()

    private val _firestoreSearchResults = MutableStateFlow<List<UserProfile>?>(null)
    val firestoreSearchResults: StateFlow<List<UserProfile>?> = _firestoreSearchResults.asStateFlow()

    private val _userSearchError = MutableStateFlow<String?>(null)
    val userSearchError: StateFlow<String?> = _userSearchError.asStateFlow()

    private var usernameCheckJob: Job? = null
    private var userSearchJob: Job? = null
    private var feedRefreshJob: Job? = null
    private val likeToggleJobs = mutableMapOf<String, Job>()
    private val pendingLikeTargets = mutableMapOf<String, Boolean>()
    private val followToggleJobs = mutableMapOf<String, Job>()
    private val pendingFollowTargets = mutableMapOf<String, Boolean>()

    init {
        viewModelScope.launch {
            val res = repository.resolveAndAuthenticateAccount(
                identifier = authIdentifier,
                passwordHash = authPasswordHash,
                authFlowMode = authFlowType.name,
                defaultDisplayName = defaultDisplayName
            )
            res.fold(
                onSuccess = { profile ->
                    _accountUserId.value = profile.userId
                },
                onFailure = { err ->
                    onAccountAuthError(err.localizedMessage ?: "Authentication failed.")
                }
            )
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    /**
     * Fetches the latest posts from Firestore on pull-to-refresh and re-attaches the
     * real-time feed listener if it previously encountered an error.
     */
    fun refreshFeed() {
        if (_isRefreshingFeed.value) return
        feedRefreshJob?.cancel()
        feedRefreshJob = viewModelScope.launch {
            _isRefreshingFeed.value = true
            val startedAtMs = System.currentTimeMillis()
            val shouldRestartListener = postsState.value is UiState.Error
            try {
                val result = repository.fetchLatestFeedPosts()
                result.fold(
                    onSuccess = { latestPosts ->
                        _manualRefreshedPosts.value = latestPosts
                        if (shouldRestartListener) {
                            _feedRefreshGeneration.value += 1
                        }
                    },
                    onFailure = { err ->
                        _statusBanner.value = err.localizedMessage
                            ?: "Could not refresh feed. Please check your connection."
                    }
                )
                val elapsed = System.currentTimeMillis() - startedAtMs
                if (elapsed < 350L) {
                    delay(350L - elapsed)
                }
            } finally {
                _isRefreshingFeed.value = false
            }
        }
    }

    fun syncFcmToken(token: String) {
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) return
        _fcmTokenState.value = cleanToken
        val accId = _accountUserId.value ?: return
        viewModelScope.launch {
            repository.saveFcmDeviceToken(accountUserId = accId, fcmToken = cleanToken)
        }
    }

    fun markNotificationDelivered(notificationId: String, markRead: Boolean = false) {
        if (notificationId.isBlank()) return
        viewModelScope.launch {
            repository.markNotificationDelivered(notificationId = notificationId, markRead = markRead)
        }
    }

    fun markNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        viewModelScope.launch {
            repository.markNotificationDelivered(notificationId = notificationId, markRead = true)
        }
    }

    fun markAllNotificationsRead() {
        val unreadIds = incomingNotificationsState.value
            .filter { !it.read && it.id.isNotBlank() }
            .map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            val res = repository.markAllNotificationsRead(unreadIds)
            res.fold(
                onSuccess = {
                    _statusBanner.value = "All notifications marked as read."
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not mark notifications as read."
                }
            )
        }
    }

    fun onUsernameInputChanged(rawInput: String) {
        usernameCheckJob?.cancel()
        if (rawInput.isEmpty()) {
            _usernameStatus.value = UsernameCheckStatus.IDLE
            return
        }
        if (LuminaRepository.hasInvalidWhitespace(rawInput)) {
            _usernameStatus.value = UsernameCheckStatus.HAS_SPACES
            return
        }
        val normalized = LuminaRepository.normalizeUsername(rawInput)
        if (normalized.isBlank()) {
            _usernameStatus.value = UsernameCheckStatus.IDLE
            return
        }
        if (!LuminaRepository.isValidUsernameFormat(normalized)) {
            _usernameStatus.value = UsernameCheckStatus.INVALID
            return
        }
        _usernameStatus.value = UsernameCheckStatus.CHECKING
        usernameCheckJob = viewModelScope.launch {
            delay(300L)
            val result = repository.checkUsernameAvailability(normalized, currentUserId)
            result.fold(
                onSuccess = { available ->
                    _usernameStatus.value = if (available) {
                        UsernameCheckStatus.AVAILABLE
                    } else {
                        UsernameCheckStatus.TAKEN
                    }
                },
                onFailure = {
                    _usernameStatus.value = UsernameCheckStatus.INVALID
                }
            )
        }
    }

    fun saveOnboardingUsername(
        rawUsername: String,
        currentProfile: UserProfile?,
        passwordHash: String? = null
    ) {
        val accId = currentProfile?.userId?.ifBlank { currentUserId } ?: currentUserId
        viewModelScope.launch {
            if (LuminaRepository.hasInvalidWhitespace(rawUsername)) {
                _statusBanner.value = "Spaces are not allowed in username."
                return@launch
            }
            _isSaving.value = true
            val res = repository.claimUsernameAndAdvance(
                accountUserId = accId,
                rawUsername = rawUsername,
                email = currentProfile?.email.orEmpty(),
                displayName = currentProfile?.displayName.orEmpty(),
                avatarBase64 = currentProfile?.avatarBase64.orEmpty(),
                previousUsername = currentProfile?.username.orEmpty(),
                nextOnboardingStep = 2,
                passwordHash = passwordHash
            )
            _isSaving.value = false
            res.onFailure { _statusBanner.value = it.localizedMessage ?: "Username is unavailable" }
        }
    }

    fun saveOnboardingProfileDetails(
        displayName: String,
        avatarBase64: String,
        bio: String,
        skip: Boolean
    ) {
        val accId = currentUserId
        viewModelScope.launch {
            _isSaving.value = true
            val fields = mutableMapOf<String, Any>("onboardingStep" to 3)
            if (!skip) {
                fields["displayName"] = displayName.trim().take(80)
                if (avatarBase64.isNotBlank()) {
                    fields["avatarBase64"] = avatarBase64
                }
                fields["bio"] = bio.trim().take(300)
            }
            val res = repository.updateProfileFields(accId, fields)
            _isSaving.value = false
            res.onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to complete profile setup" }
        }
    }

    fun updateProfilePictureImmediately(
        currentProfile: UserProfile,
        croppedAvatarBase64: String
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateProfileFields(
                accountUserId = currentProfile.userId,
                fields = mapOf("avatarBase64" to croppedAvatarBase64)
            )
            if (currentProfile.username.isNotBlank()) {
                repository.claimUsernameAndAdvance(
                    accountUserId = currentProfile.userId,
                    rawUsername = currentProfile.username,
                    email = currentProfile.email,
                    displayName = currentProfile.displayName,
                    avatarBase64 = croppedAvatarBase64,
                    previousUsername = currentProfile.username,
                    nextOnboardingStep = null
                )
            }
            _isSaving.value = false
            res.fold(
                onSuccess = { _statusBanner.value = "Profile picture updated." },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to update profile picture." }
            )
        }
    }

    fun saveEditedProfile(
        currentProfile: UserProfile,
        newDisplayName: String,
        newUsername: String,
        newBio: String,
        newAvatarBase64: String,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            if (LuminaRepository.hasInvalidWhitespace(newUsername)) {
                _isSaving.value = false
                _statusBanner.value = "Spaces are not allowed in username."
                return@launch
            }
            val normalizedNew = LuminaRepository.normalizeUsername(newUsername)
            val normalizedOld = LuminaRepository.normalizeUsername(currentProfile.username)
            val cleanDisplayName = newDisplayName.trim().take(80)
            val cleanBio = newBio.trim().take(300)
            val cleanAvatar = if (newAvatarBase64.startsWith("PRESET_")) "" else newAvatarBase64
            val effectiveUsername = normalizedNew.ifBlank { normalizedOld }

            if (effectiveUsername.isNotBlank() && LuminaRepository.isValidUsernameFormat(effectiveUsername)) {
                val claimRes = repository.claimUsernameAndAdvance(
                    accountUserId = currentProfile.userId,
                    rawUsername = effectiveUsername,
                    email = currentProfile.email,
                    displayName = cleanDisplayName,
                    avatarBase64 = cleanAvatar,
                    previousUsername = normalizedOld,
                    nextOnboardingStep = null
                )
                if (claimRes.isFailure) {
                    _isSaving.value = false
                    _statusBanner.value = claimRes.exceptionOrNull()?.localizedMessage ?: "Username unavailable"
                    return@launch
                }
            }

            val updateRes = repository.updateProfileFields(
                accountUserId = currentProfile.userId,
                fields = mapOf(
                    "displayName" to cleanDisplayName,
                    "username" to effectiveUsername,
                    "bio" to cleanBio,
                    "avatarBase64" to cleanAvatar
                )
            )
            _isSaving.value = false
            updateRes.fold(
                onSuccess = {
                    _statusBanner.value = "Profile updated."
                    onComplete()
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Failed to update profile."
                }
            )
        }
    }

    fun updateSingleSetting(key: String, value: Any, confirmationMessage: String? = null) {
        viewModelScope.launch {
            val res = repository.updateProfileFields(currentUserId, mapOf(key to value))
            res.fold(
                onSuccess = {
                    if (confirmationMessage != null) {
                        _statusBanner.value = confirmationMessage
                    }
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Failed to update setting"
                }
            )
        }
    }

    fun queryFirestoreUsers(rawQuery: String, immediate: Boolean = false) {
        _searchQuery.value = rawQuery
        userSearchJob?.cancel()
        val trimmed = rawQuery.trim()
        if (trimmed.isBlank()) {
            _isSearchingUsers.value = false
            _userSearchError.value = null
            _firestoreSearchResults.value = null
            return
        }
        _isSearchingUsers.value = true
        _userSearchError.value = null
        userSearchJob = viewModelScope.launch {
            if (!immediate) {
                delay(220L)
            }
            val res = repository.searchUsersByUsernameOrDisplayName(trimmed)
            _isSearchingUsers.value = false
            res.fold(
                onSuccess = { matches ->
                    _userSearchError.value = null
                    _firestoreSearchResults.value = matches
                },
                onFailure = { err ->
                    _userSearchError.value = err.localizedMessage ?: "Search failed. Please try again."
                    _firestoreSearchResults.value = null
                }
            )
        }
    }

    fun recordRecentSearch(term: String) {
        val cleaned = term.trim().take(60)
        if (cleaned.isBlank()) return
        val store = recentSearchesStore
        val scopeId = currentUserId
        if (store != null && scopeId.isNotBlank()) {
            viewModelScope.launch {
                store.addRecentSearch(scopeId, cleaned)
            }
        } else {
            val current = _fallbackRecentSearches.value.toMutableList()
            current.removeAll { it.equals(cleaned, ignoreCase = true) }
            current.add(0, cleaned)
            _fallbackRecentSearches.value = current.take(10)
        }
    }

    fun removeRecentSearch(term: String) {
        val cleaned = term.trim()
        if (cleaned.isBlank()) return
        val store = recentSearchesStore
        val scopeId = currentUserId
        if (store != null && scopeId.isNotBlank()) {
            viewModelScope.launch {
                store.removeRecentSearch(scopeId, cleaned)
            }
        } else {
            _fallbackRecentSearches.value = _fallbackRecentSearches.value.filterNot {
                it.equals(cleaned, ignoreCase = true)
            }
        }
    }

    fun clearSearchHistory() {
        val store = recentSearchesStore
        val scopeId = currentUserId
        if (store != null && scopeId.isNotBlank()) {
            viewModelScope.launch {
                store.clearRecentSearches(scopeId)
            }
        } else {
            _fallbackRecentSearches.value = emptyList()
        }
        _statusBanner.value = "Recent searches cleared."
    }

    fun publishPhotoPost(
        currentProfile: UserProfile,
        imageJpegBytes: ByteArray,
        caption: String,
        hashtags: String,
        locationTag: String,
        taggedUsernames: String,
        aspectRatioLabel: String,
        commentsEnabled: Boolean,
        collaborators: List<UserProfile> = emptyList(),
        requestType: String = "COLLABORATION",
        onPublished: () -> Unit
    ) {
        if (_uploadProgress.value != null) return // Prevent duplicate submissions
        viewModelScope.launch {
            if (imageJpegBytes.isEmpty()) {
                _uploadError.value = "Please select and crop a photo first."
                _statusBanner.value = "Please select and crop a photo first."
                return@launch
            }
            _uploadError.value = null
            _uploadSuccess.value = false
            _uploadStatusLabel.value = "Uploading..."
            _uploadProgress.value = 0.08f

            val postId = repository.generatePostId()
            val storageUploadResult = withTimeoutOrNull(6_000L) {
                repository.uploadPostImageToStorage(
                    postId = postId,
                    jpegBytes = imageJpegBytes,
                    onProgress = { fraction ->
                        val scaledProgress = (0.08f + fraction * 0.62f).coerceIn(0.08f, 0.70f)
                        _uploadProgress.value = scaledProgress
                        val pct = (fraction * 100f).toInt().coerceIn(0, 100)
                        _uploadStatusLabel.value = "Uploading ($pct%)..."
                    }
                )
            }
            val uploadedMedia = storageUploadResult?.getOrNull()

            // Seamless high-quality Firestore persistence when Cloud Storage is unavailable
            val fallbackBase64 = if (uploadedMedia == null) {
                _uploadStatusLabel.value = "Preparing HD photo..."
                _uploadProgress.value = 0.65f
                val avatarLen = currentProfile.avatarBase64.length
                // Stay safely under both Firestore's 1 MiB document cap and firestore.rules (<= 800,000 chars)
                val safePostBudget = (860_000 - avatarLen).coerceIn(180_000, 760_000)
                withContext(Dispatchers.Default) {
                    ImageUtils.jpegBytesToBestQualityBase64(
                        jpegBytes = imageJpegBytes,
                        maxBase64Chars = safePostBudget
                    )
                }
            } else {
                ""
            }

            if (uploadedMedia == null && fallbackBase64.isBlank()) {
                _uploadProgress.value = null
                val friendlyError = "Could not process photo. Please choose another image."
                _uploadError.value = friendlyError
                _statusBanner.value = friendlyError
                return@launch
            }

            _uploadStatusLabel.value = "Sharing post..."
            _uploadProgress.value = 0.88f

            val res = repository.createPost(
                accountUserId = currentProfile.userId,
                authorUsername = currentProfile.username,
                authorDisplayName = currentProfile.displayName,
                authorAvatarBase64 = currentProfile.avatarBase64,
                imageUrl = uploadedMedia?.downloadUrl.orEmpty(),
                imageStoragePath = uploadedMedia?.storagePath.orEmpty(),
                imageBase64 = fallbackBase64,
                caption = caption,
                hashtags = hashtags,
                locationTag = locationTag,
                taggedUsernames = taggedUsernames,
                aspectRatioLabel = aspectRatioLabel,
                commentsEnabled = commentsEnabled,
                postId = postId
            )

            res.fold(
                onSuccess = { createdPostId ->
                    _uploadProgress.value = 1.0f
                    _uploadStatusLabel.value = "Published!"
                    delay(180L)
                    _uploadProgress.value = null

                    // Dispatch real-time Collaboration / Mention requests to every tagged/invited user
                    val invitedUsers = LinkedHashMap<String, UserProfile>()
                    collaborators.forEach { if (it.userId != currentProfile.userId) invitedUsers[it.userId] = it }
                    val allUsersByHandle = registeredUsersState.value.associateBy { it.username.lowercase() }
                    taggedUsernames.split(",")
                        .map { it.trim().removePrefix("@").lowercase() }
                        .filter { it.isNotBlank() }
                        .forEach { handle ->
                            allUsersByHandle[handle]?.let { target ->
                                if (target.userId != currentProfile.userId) {
                                    invitedUsers[target.userId] = target
                                }
                            }
                        }

                    val collabPreviewImage = if (invitedUsers.isNotEmpty()) {
                        uploadedMedia?.downloadUrl?.takeIf { it.isNotBlank() }
                            ?: withContext(Dispatchers.Default) {
                                ImageUtils.jpegBytesToBestQualityBase64(
                                    jpegBytes = imageJpegBytes,
                                    maxBase64Chars = 160_000
                                )
                            }
                    } else {
                        ""
                    }

                    invitedUsers.values.forEach { targetUser ->
                        val collabRes = repository.sendCollaborationRequest(
                            postId = createdPostId,
                            postImageBase64 = collabPreviewImage,
                            postCaption = caption,
                            fromProfile = currentProfile,
                            toProfile = targetUser,
                            requestType = requestType
                        )
                        if (collabRes.isSuccess) {
                            val senderHandle = currentProfile.username.ifBlank { "creator" }
                            val notifTitle = if (requestType == "MENTION") "New Mention" else "Collaboration Request"
                            val notifBody = if (requestType == "MENTION") {
                                "@$senderHandle mentioned you in a post."
                            } else {
                                "@$senderHandle invited you to collaborate on a post."
                            }
                            repository.createNotificationEvent(
                                recipientUserId = targetUser.userId,
                                senderUserId = currentProfile.userId,
                                senderUsername = senderHandle,
                                senderDisplayName = currentProfile.displayName,
                                type = LuminaNotificationHelper.TYPE_COLLABORATION_REQUEST,
                                title = notifTitle,
                                body = notifBody,
                                targetId = createdPostId
                            )
                        }
                    }

                    _statusBanner.value = "Post shared."

                    _uploadSuccess.value = true
                    delay(800L)
                    _uploadSuccess.value = false
                    onPublished()
                },
                onFailure = { err ->
                    _uploadProgress.value = null
                    val message = err.localizedMessage ?: "Could not share post."
                    _uploadError.value = message
                    _statusBanner.value = message
                }
            )
        }
    }

    fun respondToCollaborationRequest(
        request: CollaborationRequest,
        accept: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.respondToCollaborationRequest(request.id, accept)
            res.fold(
                onSuccess = {
                    _statusBanner.value = if (accept) {
                        "Accepted collaboration with @${request.fromUsername}!"
                    } else {
                        "Declined request from @${request.fromUsername}."
                    }
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not update request."
                }
            )
        }
    }

    fun resetUploadState() {
        _uploadProgress.value = null
        _uploadSuccess.value = false
        _uploadError.value = null
        _uploadStatusLabel.value = "Preparing image..."
    }

    fun toggleLike(post: Post) {
        val postId = post.id
        if (postId.isBlank()) return
        val currentlyLiked = pendingLikeTargets[postId]
            ?: allLikesState.value.any { it.postId == postId && it.userId == currentUserId }
        val nextLiked = !currentlyLiked
        pendingLikeTargets[postId] = nextLiked
        likeToggleJobs[postId]?.cancel()
        likeToggleJobs[postId] = viewModelScope.launch {
            val res = repository.togglePostLike(
                postId = postId,
                accountUserId = currentUserId,
                targetLiked = nextLiked
            )
            pendingLikeTargets.remove(postId)
            res.fold(
                onSuccess = { isNowLiked ->
                    if (isNowLiked && post.userId.isNotBlank() && post.userId != currentUserId) {
                        val me = (profileState.value as? UiState.Success)?.data
                        val myHandle = me?.username?.ifBlank { "user" } ?: "user"
                        val myName = me?.displayName?.ifBlank { myHandle } ?: myHandle
                        val captionSnippet = post.caption.trim().take(60)
                        val bodyText = if (captionSnippet.isNotBlank()) {
                            "@$myHandle liked your post: \"$captionSnippet\""
                        } else {
                            "@$myHandle liked your post."
                        }
                        repository.createNotificationEvent(
                            recipientUserId = post.userId,
                            senderUserId = currentUserId,
                            senderUsername = myHandle,
                            senderDisplayName = myName,
                            type = LuminaNotificationHelper.TYPE_POST_LIKE,
                            title = "New Like",
                            body = bodyText,
                            targetId = postId
                        )
                    }
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not update like"
                }
            )
        }
    }

    fun toggleSavePost(post: Post) {
        viewModelScope.launch {
            val res = repository.toggleSavedPost(post.id, currentUserId)
            res.fold(
                onSuccess = { saved ->
                    _statusBanner.value = if (saved) {
                        "Post saved to your private collection."
                    } else {
                        "Removed from saved posts."
                    }
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not update saved status"
                }
            )
        }
    }

    fun reportPost(
        post: Post,
        reporterProfile: UserProfile,
        reason: String,
        details: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.submitPostReport(
                post = post,
                reporterProfile = reporterProfile,
                reason = reason,
                details = details
            )
            _isSaving.value = false
            res.fold(
                onSuccess = {
                    _statusBanner.value = "Report submitted to moderation. Thank you for keeping Lumina safe."
                    onComplete()
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Failed to submit report."
                }
            )
        }
    }

    fun addComment(post: Post, currentProfile: UserProfile, commentText: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.addPostComment(post, currentProfile, commentText)
            res.fold(
                onSuccess = { onComplete() },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to post comment" }
            )
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        viewModelScope.launch {
            val res = repository.deletePostComment(postId = postId, commentId = commentId)
            res.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to delete comment"
            }
        }
    }

    fun toggleFollow(targetUserId: String) {
        if (targetUserId.isBlank()) return
        if (targetUserId == currentUserId) {
            _statusBanner.value = "You cannot follow yourself."
            return
        }
        val currentlyFollowing = pendingFollowTargets[targetUserId]
            ?: (followingSubCollectionState.value.any { it.followingId == targetUserId } ||
                allFollowsState.value.any { it.followerId == currentUserId && it.followingId == targetUserId })
        val nextFollowing = !currentlyFollowing
        pendingFollowTargets[targetUserId] = nextFollowing
        val targetProfile = registeredUsersState.value.firstOrNull { it.userId == targetUserId }

        followToggleJobs[targetUserId]?.cancel()
        followToggleJobs[targetUserId] = viewModelScope.launch {
            val res = repository.toggleFollowUser(
                followerUserId = currentUserId,
                targetUserId = targetUserId,
                targetProfile = targetProfile,
                targetFollowing = nextFollowing
            )
            if (pendingFollowTargets[targetUserId] == nextFollowing) {
                pendingFollowTargets.remove(targetUserId)
            }
            res.fold(
                onSuccess = { isNowFollowing ->
                    if (isNowFollowing) {
                        val sender = (profileState.value as? UiState.Success)?.data
                        val senderHandle = sender?.username?.ifBlank { "creator" } ?: "creator"
                        repository.createNotificationEvent(
                            recipientUserId = targetUserId,
                            senderUserId = currentUserId,
                            senderUsername = senderHandle,
                            senderDisplayName = sender?.displayName.orEmpty(),
                            type = LuminaNotificationHelper.TYPE_NEW_FOLLOWER,
                            title = "New Follower",
                            body = "@$senderHandle started following you.",
                            targetId = currentUserId
                        )
                    }
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not update follow status"
                }
            )
        }
    }

    fun deletePost(post: Post) {
        if (post.userId != currentUserId) return
        viewModelScope.launch {
            val res = repository.deletePost(post.id)
            res.onSuccess { _statusBanner.value = "Post deleted." }
        }
    }

    fun openConversation(conversationId: String) {
        _activeConversationId.value = conversationId
    }

    fun closeConversation() {
        val activeId = _activeConversationId.value
        if (activeId != null) {
            val activeConv = (conversationsState.value as? UiState.Success)?.data
                ?.firstOrNull { it.id == activeId }
            if (activeConv != null && activeConv.myTypingFor(currentUserId)) {
                updateTypingStatus(activeConv, isTyping = false)
            }
        }
        _activeConversationId.value = null
    }

    fun updateTypingStatus(
        conversation: Conversation,
        isTyping: Boolean
    ) {
        if (conversation.id.isBlank() || currentUserId.isBlank()) return
        if (conversation.myTypingFor(currentUserId) == isTyping) return
        val typingField = conversation.typingFieldFor(currentUserId)
        viewModelScope.launch {
            repository.updateTypingStatus(
                conversationId = conversation.id,
                typingField = typingField,
                isTyping = isTyping
            )
        }
    }

    fun startOrOpenDirectConversation(
        currentProfile: UserProfile,
        peerProfile: UserProfile,
        onReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.getOrCreateDirectConversation(currentProfile, peerProfile)
            res.fold(
                onSuccess = { convId ->
                    openConversation(convId)
                    onReady(convId)
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not open conversation"
                }
            )
        }
    }

    private val inFlightReadMessageIds = mutableSetOf<String>()

    fun sendChatMessage(
        conversation: Conversation,
        text: String,
        imageBase64: String = ""
    ) {
        if (text.isBlank() && imageBase64.isBlank()) return
        val typingField = conversation.typingFieldFor(currentUserId)
        val recipientUnreadField = conversation.peerUnreadFieldFor(currentUserId)
        viewModelScope.launch {
            val res = repository.sendMessage(
                conversationId = conversation.id,
                senderUserId = currentUserId,
                text = text,
                imageBase64 = imageBase64,
                typingFieldToReset = typingField,
                recipientUnreadField = recipientUnreadField
            )
            res.fold(
                onSuccess = {
                    val recipientId = conversation.peerIdFor(currentUserId)
                    if (recipientId.isNotBlank() && recipientId != currentUserId) {
                        val sender = (profileState.value as? UiState.Success)?.data
                        val senderHandle = sender?.username?.ifBlank { "creator" } ?: "creator"
                        val previewBody = text.trim().ifBlank { "Sent a photo" }
                        repository.createNotificationEvent(
                            recipientUserId = recipientId,
                            senderUserId = currentUserId,
                            senderUsername = senderHandle,
                            senderDisplayName = sender?.displayName.orEmpty(),
                            type = LuminaNotificationHelper.TYPE_NEW_MESSAGE,
                            title = "New message from @$senderHandle",
                            body = previewBody,
                            targetId = conversation.id
                        )
                    }
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Failed to send message"
                }
            )
        }
    }

    fun markConversationRead(
        conversation: Conversation,
        messages: List<ChatMessage>
    ) {
        val unreadIds = messages
            .filter { msg ->
                msg.id.isNotBlank() &&
                    msg.senderId != currentUserId &&
                    !msg.readByRecipient &&
                    msg.id !in inFlightReadMessageIds
            }
            .map { it.id }

        val needsConvReset = conversation.unreadCountFor(currentUserId) > 0 ||
            (conversation.lastSenderId.isNotBlank() &&
                conversation.lastSenderId != currentUserId &&
                !conversation.lastMessageRead)

        if (unreadIds.isEmpty() && !needsConvReset) return

        inFlightReadMessageIds.addAll(unreadIds)
        viewModelScope.launch {
            val res = repository.markConversationMessagesRead(
                conversation = conversation,
                currentUserId = currentUserId,
                unreadMessageIds = unreadIds
            )
            if (res.isFailure) {
                inFlightReadMessageIds.removeAll(unreadIds.toSet())
            }
        }
    }

    fun deleteChatMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            val res = repository.deleteMessage(conversationId, messageId)
            res.fold(
                onSuccess = { _statusBanner.value = "Message deleted." },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Could not delete message" }
            )
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            val res = repository.deleteConversation(conversationId)
            res.fold(
                onSuccess = {
                    if (_activeConversationId.value == conversationId) {
                        _activeConversationId.value = null
                    }
                    _statusBanner.value = "Conversation deleted."
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not delete conversation"
                }
            )
        }
    }

    fun observeUserHighlights(userId: String): Flow<UiState<List<com.example.data.StoryHighlight>>> {
        if (userId.isBlank()) return flowOf(UiState.Success(emptyList()))
        return repository.observeUserHighlights(userId)
            .map<List<com.example.data.StoryHighlight>, UiState<List<com.example.data.StoryHighlight>>> {
                UiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: "Failed to load highlights"))
            }
    }

    fun saveStoryHighlight(
        highlightId: String?,
        title: String,
        selectedPosts: List<Post>,
        coverPost: Post?,
        onComplete: () -> Unit = {}
    ) {
        val ownerId = currentUserId
        if (ownerId.isBlank()) return
        val cleanTitle = title.trim().take(32)
        val orderedPosts = selectedPosts.distinctBy { it.id }.take(30)
        if (cleanTitle.isBlank()) {
            _statusBanner.value = "Enter a title."
            return
        }
        if (orderedPosts.isEmpty()) {
            _statusBanner.value = "Select at least one post."
            return
        }
        val effectiveCover = coverPost ?: orderedPosts.first()
        viewModelScope.launch {
            _isSaving.value = true
            val res: Result<Any> = if (highlightId.isNullOrBlank()) {
                repository.createStoryHighlight(
                    accountUserId = ownerId,
                    title = cleanTitle,
                    postIds = orderedPosts.map { it.id },
                    coverImageUrl = effectiveCover.imageUrl,
                    coverImageBase64 = effectiveCover.imageBase64
                )
            } else {
                repository.updateStoryHighlight(
                    accountUserId = ownerId,
                    highlightId = highlightId,
                    title = cleanTitle,
                    postIds = orderedPosts.map { it.id },
                    coverImageUrl = effectiveCover.imageUrl,
                    coverImageBase64 = effectiveCover.imageBase64
                )
            }
            _isSaving.value = false
            res.fold(
                onSuccess = {
                    _statusBanner.value = if (highlightId.isNullOrBlank()) {
                        "Highlight created."
                    } else {
                        "Highlight updated."
                    }
                    onComplete()
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not save highlight."
                }
            )
        }
    }

    fun deleteStoryHighlight(highlightId: String, onComplete: () -> Unit = {}) {
        val ownerId = currentUserId
        if (ownerId.isBlank() || highlightId.isBlank()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteStoryHighlight(ownerId, highlightId)
            _isSaving.value = false
            res.fold(
                onSuccess = {
                    _statusBanner.value = "Highlight deleted."
                    onComplete()
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not delete highlight."
                }
            )
        }
    }

    fun publishStory(
        currentProfile: UserProfile,
        imageJpegBytes: ByteArray,
        fallbackBase64: String,
        caption: String,
        locationTag: String,
        onComplete: () -> Unit = {}
    ) {
        if (imageJpegBytes.isEmpty() && fallbackBase64.isBlank()) {
            _statusBanner.value = "Select a photo first."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val storyId = repository.generateStoryId()
            val storageRes = if (imageJpegBytes.isNotEmpty()) {
                withTimeoutOrNull(6_000L) {
                    repository.uploadStoryImageToStorage(storyId, imageJpegBytes)
                }
            } else {
                null
            }
            val uploaded = storageRes?.getOrNull()
            val resolvedFallbackBase64 = if (uploaded != null) {
                ""
            } else {
                val safeStoryBudget = (860_000 - currentProfile.avatarBase64.length)
                    .coerceIn(180_000, 780_000)
                if (imageJpegBytes.isNotEmpty()) {
                    withContext(Dispatchers.Default) {
                        ImageUtils.jpegBytesToBestQualityBase64(
                            jpegBytes = imageJpegBytes,
                            maxBase64Chars = safeStoryBudget
                        )
                    }
                } else {
                    fallbackBase64.take(safeStoryBudget)
                }
            }
            val createRes = repository.createStory(
                accountUserId = currentProfile.userId,
                authorUsername = currentProfile.username,
                authorDisplayName = currentProfile.displayName,
                authorAvatarBase64 = currentProfile.avatarBase64,
                imageUrl = uploaded?.downloadUrl.orEmpty(),
                imageStoragePath = uploaded?.storagePath.orEmpty(),
                imageBase64 = resolvedFallbackBase64,
                caption = caption,
                locationTag = locationTag,
                storyId = storyId
            )
            _isSaving.value = false
            createRes.fold(
                onSuccess = {
                    _statusBanner.value = "Story shared."
                    onComplete()
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not share story."
                }
            )
        }
    }

    fun deleteStory(storyId: String, onComplete: () -> Unit = {}) {
        if (storyId.isBlank()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteStory(storyId)
            _isSaving.value = false
            res.fold(
                onSuccess = {
                    _statusBanner.value = "Story deleted."
                    onComplete()
                },
                onFailure = {
                    _statusBanner.value = it.localizedMessage ?: "Could not delete story."
                }
            )
        }
    }

    fun markStoryViewed(story: Story, viewerProfile: UserProfile) {
        if (story.id.isBlank()) return
        if (story.id !in _viewedStoryIds.value) {
            _viewedStoryIds.value = _viewedStoryIds.value + story.id
        }
        if (story.userId == viewerProfile.userId) return
        viewModelScope.launch {
            repository.recordStoryView(story.id, viewerProfile)
        }
    }

    fun observeStoryViews(storyId: String): Flow<List<StoryView>> {
        return repository.observeStoryViews(storyId)
    }

    fun deleteAccount(currentUsername: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteAccountData(currentUserId, currentUsername)
            _isSaving.value = false
            res.fold(
                onSuccess = { onDeleted() },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to delete account data" }
            )
        }
    }
}
