package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.LuminaRepository
import com.example.data.RecentSearchesStore
import com.example.data.UiState
import com.example.data.configureAppCheck
import com.example.notifications.LuminaNotificationHelper
import com.example.ui.AUTH_PREFS_NAME
import com.example.ui.AuthFlowResultType
import com.example.ui.AuthScreen
import com.example.ui.EditProfileScreen
import com.example.ui.HomeScreen
import com.example.ui.LuminaBottomNavigationBar
import com.example.ui.LuminaViewModel
import com.example.ui.MainTab
import com.example.ui.MessagesScreen
import com.example.ui.OnboardingScreen
import com.example.ui.NotificationsScreen
import com.example.ui.PostDeepLinkHelper
import com.example.ui.ProfileScreen
import com.example.ui.SearchScreen
import com.example.ui.SettingsScreen
import com.example.ui.UploadScreen
import com.example.ui.signOut
import com.example.ui.theme.LuminaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingNotificationDeepLink = MutableStateFlow<Pair<String, String>?>(null)
    private val pendingPostDeepLinkId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check & Notification Channels before any UI or Firebase operations
        configureAppCheck(this, intent)
        LuminaNotificationHelper.createNotificationChannels(this)
        extractIncomingDeepLinks(intent)

        enableEdgeToEdge()

        // STEP 2: Initialize UI
        setContent {
            val deepLink by pendingNotificationDeepLink.collectAsState()
            val postDeepLinkId by pendingPostDeepLinkId.collectAsState()
            LuminaAppRoot(
                pendingNotificationDeepLink = deepLink,
                onConsumeNotificationDeepLink = { pendingNotificationDeepLink.value = null },
                pendingPostDeepLinkId = postDeepLinkId,
                onConsumePostDeepLink = { pendingPostDeepLinkId.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingDeepLinks(intent)
    }

    private fun extractIncomingDeepLinks(intent: Intent?) {
        val postId = PostDeepLinkHelper.extractPostIdFromIntent(intent)
        if (!postId.isNullOrBlank()) {
            pendingPostDeepLinkId.value = postId
        }

        val extras = intent?.extras ?: return
        val type = extras.getString(LuminaNotificationHelper.EXTRA_NOTIF_TYPE)
            ?: extras.getString("type")
            ?: return
        val targetId = extras.getString(LuminaNotificationHelper.EXTRA_NOTIF_TARGET_ID)
            ?: extras.getString("targetId")
            ?: ""
        if (type.isNotBlank()) {
            pendingNotificationDeepLink.value = type to targetId
        }
    }
}

private enum class OverlayRoute {
    NONE,
    EDIT_PROFILE,
    SETTINGS,
    NOTIFICATIONS
}

@Composable
fun LuminaAppRoot(
    pendingNotificationDeepLink: Pair<String, String>? = null,
    onConsumeNotificationDeepLink: () -> Unit = {},
    pendingPostDeepLinkId: String? = null,
    onConsumePostDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var hasCompletedLoginPrompt by remember {
        mutableStateOf(
            Firebase.auth.currentUser != null && prefs.getBoolean("has_active_session", false)
        )
    }
    var authIdentifier by remember {
        mutableStateOf(prefs.getString("active_identifier", "") ?: "")
    }
    var authPasswordHash by remember {
        mutableStateOf(prefs.getString("active_password_hash", "") ?: "")
    }
    var authFlowType by remember {
        mutableStateOf(
            try {
                val savedFlow = prefs.getString("active_flow_type", AuthFlowResultType.GOOGLE_DIRECT_AUTO.name)
                AuthFlowResultType.valueOf(savedFlow ?: AuthFlowResultType.GOOGLE_DIRECT_AUTO.name)
            } catch (_: Exception) {
                AuthFlowResultType.GOOGLE_DIRECT_AUTO
            }
        )
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser == null) {
                hasCompletedLoginPrompt = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null || !hasCompletedLoginPrompt) {
        // Strictly follow Device System Light/Dark theme before login
        LuminaTheme(themeMode = "SYSTEM") {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                AuthScreen(
                    onAuthSuccess = { identifier, passwordHash, flowType ->
                        authIdentifier = identifier
                        authPasswordHash = passwordHash
                        authFlowType = flowType
                        currentUser = Firebase.auth.currentUser
                        hasCompletedLoginPrompt = true
                    }
                )
            }
        }
    } else {
        val authUid = user.uid
        val googleEmail = user.email.orEmpty().trim().lowercase()
        val defaultName = user.displayName.orEmpty().ifBlank {
            authIdentifier.substringBefore("@")
        }
        key(authUid, authIdentifier, authPasswordHash, authFlowType) {
            AuthenticatedLuminaShell(
                authUid = authUid,
                googleEmail = googleEmail,
                defaultDisplayName = defaultName,
                authIdentifier = authIdentifier,
                authPasswordHash = authPasswordHash,
                authFlowType = authFlowType,
                pendingNotificationDeepLink = pendingNotificationDeepLink,
                onConsumeNotificationDeepLink = onConsumeNotificationDeepLink,
                pendingPostDeepLinkId = pendingPostDeepLinkId,
                onConsumePostDeepLink = onConsumePostDeepLink,
                onReturnToLogin = {
                    prefs.edit()
                        .putBoolean("has_active_session", false)
                        .remove("active_identifier")
                        .remove("active_password_hash")
                        .commit()
                    hasCompletedLoginPrompt = false
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedLuminaShell(
    authUid: String,
    googleEmail: String,
    defaultDisplayName: String,
    authIdentifier: String,
    authPasswordHash: String,
    authFlowType: AuthFlowResultType,
    pendingNotificationDeepLink: Pair<String, String>?,
    onConsumeNotificationDeepLink: () -> Unit,
    pendingPostDeepLinkId: String?,
    onConsumePostDeepLink: () -> Unit,
    onReturnToLogin: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: LuminaViewModel = viewModel(
        key = "$authUid-$authIdentifier-$authPasswordHash-${authFlowType.name}",
        factory = androidx.lifecycle.viewmodel.viewModelFactory {
            addInitializer(LuminaViewModel::class) {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LuminaViewModel(
                    repository = LuminaRepository(db),
                    firebaseAuthUid = authUid,
                    defaultDisplayName = defaultDisplayName,
                    authIdentifier = authIdentifier,
                    authPasswordHash = authPasswordHash,
                    authFlowType = authFlowType,
                    recentSearchesStore = RecentSearchesStore(app.applicationContext)
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsState()
    val postsState by viewModel.postsState.collectAsState()
    val allLikes by viewModel.allLikesState.collectAsState()
    val savedPosts by viewModel.savedPostsState.collectAsState()
    val userReports by viewModel.userReportsState.collectAsState()
    val allComments by viewModel.allCommentsState.collectAsState()
    val allFollows by viewModel.allFollowsState.collectAsState()
    val followingEntries by viewModel.followingSubCollectionState.collectAsState()
    val registeredUsersUiState by viewModel.registeredUsersUiState.collectAsState()
    val registeredUsers by viewModel.registeredUsersState.collectAsState()
    val collaborationRequests by viewModel.collaborationRequestsState.collectAsState()
    val incomingNotifications by viewModel.incomingNotificationsState.collectAsState()
    val conversationsState by viewModel.conversationsState.collectAsState()
    val activeStories by viewModel.activeStoriesState.collectAsState()
    val viewedStoryIds by viewModel.viewedStoryIdsState.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val isRefreshingFeed by viewModel.isRefreshingFeed.collectAsState()

    val currentProfile = (profileState as? UiState.Success)?.data
    val themeMode = currentProfile?.themeMode?.ifBlank { "SYSTEM" } ?: "SYSTEM"

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var activeOverlay by remember { mutableStateOf(OverlayRoute.NONE) }
    var inspectedProfileUserId by remember { mutableStateOf<String?>(null) }
    var notificationTargetPostId by remember { mutableStateOf<String?>(null) }

    val openUserProfile: (String) -> Unit = { targetUserId ->
        activeOverlay = OverlayRoute.NONE
        inspectedProfileUserId = if (targetUserId == currentProfile?.userId) null else targetUserId
        currentTab = MainTab.PROFILE
    }

    var hasRequestedNotificationPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    LuminaNotificationHelper.saveCachedFcmToken(context, token)
                    viewModel.syncFcmToken(token)
                }
            }
        }
    }

    // Request Android 13+ POST_NOTIFICATIONS runtime permission once onboarding completes
    LaunchedEffect(currentProfile?.userId, currentProfile?.onboardingStep) {
        val profile = currentProfile ?: return@LaunchedEffect
        if (profile.onboardingStep >= 3 &&
            !hasRequestedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !LuminaNotificationHelper.hasNotificationPermission(context)
        ) {
            hasRequestedNotificationPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Cache notification preferences locally & sync device FCM token to Firestore /fcm_tokens/{userId}
    LaunchedEffect(
        currentProfile?.userId,
        currentProfile?.notifyPush,
        currentProfile?.notifyMessages,
        currentProfile?.notifyFollowers,
        currentProfile?.notifyLikes
    ) {
        val profile = currentProfile ?: return@LaunchedEffect
        LuminaNotificationHelper.cacheNotificationPreferences(
            context = context,
            accountUserId = profile.userId,
            notifyPush = profile.notifyPush,
            notifyMessages = profile.notifyMessages,
            notifyFollowers = profile.notifyFollowers,
            notifyLikes = profile.notifyLikes
        )
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            if (!token.isNullOrBlank()) {
                LuminaNotificationHelper.saveCachedFcmToken(context, token)
                viewModel.syncFcmToken(token)
            }
        }
    }

    // Deliver incoming real-time Firestore notification events as native Android notifications
    val locallyDispatchedNotificationIds = remember(currentProfile?.userId) { mutableSetOf<String>() }
    LaunchedEffect(incomingNotifications, currentProfile?.userId) {
        val myUserId = currentProfile?.userId ?: return@LaunchedEffect
        incomingNotifications.forEach { event ->
            if (!event.delivered &&
                event.id.isNotBlank() &&
                event.senderUserId != myUserId &&
                locallyDispatchedNotificationIds.add(event.id)
            ) {
                LuminaNotificationHelper.showPushNotification(
                    context = context,
                    type = event.type,
                    title = event.title,
                    body = event.body,
                    targetId = event.targetId,
                    notificationKey = event.id
                )
                viewModel.markNotificationDelivered(event.id)
            }
        }
    }

    // Handle deep-link navigation when user taps a push notification
    LaunchedEffect(pendingNotificationDeepLink, currentProfile?.onboardingStep) {
        val deepLink = pendingNotificationDeepLink ?: return@LaunchedEffect
        if ((currentProfile?.onboardingStep ?: 0) < 3) return@LaunchedEffect
        val (notifType, targetId) = deepLink
        activeOverlay = OverlayRoute.NONE
        when (notifType) {
            LuminaNotificationHelper.TYPE_NEW_MESSAGE -> {
                currentTab = MainTab.MESSAGES
                if (targetId.isNotBlank()) {
                    viewModel.openConversation(targetId)
                }
            }
            LuminaNotificationHelper.TYPE_NEW_FOLLOWER -> {
                if (targetId.isNotBlank()) {
                    openUserProfile(targetId)
                } else {
                    activeOverlay = OverlayRoute.NOTIFICATIONS
                }
            }
            LuminaNotificationHelper.TYPE_POST_LIKE -> {
                if (targetId.isNotBlank()) {
                    notificationTargetPostId = targetId
                    currentTab = MainTab.HOME
                } else {
                    activeOverlay = OverlayRoute.NOTIFICATIONS
                }
            }
            LuminaNotificationHelper.TYPE_COLLABORATION_REQUEST -> {
                activeOverlay = OverlayRoute.NOTIFICATIONS
            }
        }
        onConsumeNotificationDeepLink()
    }

    // Route incoming post deep links (lumina://post/{postId} or https://lumina.app/post/{postId}) to Home feed
    LaunchedEffect(pendingPostDeepLinkId, currentProfile?.onboardingStep) {
        if (!pendingPostDeepLinkId.isNullOrBlank() && (currentProfile?.onboardingStep ?: 0) >= 3) {
            activeOverlay = OverlayRoute.NONE
            currentTab = MainTab.HOME
        }
    }

    LuminaTheme(themeMode = themeMode) {
        val colorScheme = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colorScheme.background
        ) {
            when (val pState = profileState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = colorScheme.primary)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Loading your Lumina account...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = pState.message,
                                color = colorScheme.error,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onReturnToLogin,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                )
                            ) {
                                Text(
                                    text = "Back to Login / Sign Up",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val profile = pState.data
                    if (profile == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colorScheme.primary)
                        }
                    } else if (profile.onboardingStep < 3) {
                        OnboardingScreen(
                            profile = profile,
                            viewModel = viewModel
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars)
                        ) {
                            when (activeOverlay) {
                                OverlayRoute.EDIT_PROFILE -> {
                                    EditProfileScreen(
                                        profile = profile,
                                        viewModel = viewModel,
                                        onClose = { activeOverlay = OverlayRoute.NONE }
                                    )
                                }

                                OverlayRoute.SETTINGS -> {
                                    SettingsScreen(
                                        profile = profile,
                                        viewModel = viewModel,
                                        onOpenEditProfile = { activeOverlay = OverlayRoute.EDIT_PROFILE },
                                        onSignOut = {
                                            signOut(
                                                context = context,
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onSignOutComplete = onReturnToLogin
                                            )
                                        },
                                        onClose = { activeOverlay = OverlayRoute.NONE }
                                    )
                                }

                                OverlayRoute.NOTIFICATIONS -> {
                                    val loadedPosts = (postsState as? UiState.Success)?.data.orEmpty()
                                    val followedIds = remember(followingEntries, allFollows, profile.userId) {
                                        followingEntries.map { it.followingId }.toSet() +
                                            allFollows.filter { it.followerId == profile.userId }
                                                .map { it.followingId }
                                                .toSet()
                                    }
                                    NotificationsScreen(
                                        currentProfile = profile,
                                        notifications = incomingNotifications,
                                        collaborationRequests = collaborationRequests,
                                        posts = loadedPosts,
                                        registeredUsers = registeredUsers,
                                        followedUserIds = followedIds,
                                        onMarkNotificationRead = { notifId ->
                                            viewModel.markNotificationRead(notifId)
                                        },
                                        onMarkAllNotificationsRead = {
                                            viewModel.markAllNotificationsRead()
                                        },
                                        onRespondCollabRequest = { req, accept ->
                                            viewModel.respondToCollaborationRequest(req, accept)
                                        },
                                        onToggleFollow = { targetUserId ->
                                            viewModel.toggleFollow(targetUserId)
                                        },
                                        onOpenUserProfile = openUserProfile,
                                        onOpenPost = { postId ->
                                            activeOverlay = OverlayRoute.NONE
                                            notificationTargetPostId = postId
                                            currentTab = MainTab.HOME
                                        },
                                        onOpenConversation = { convId ->
                                            activeOverlay = OverlayRoute.NONE
                                            currentTab = MainTab.MESSAGES
                                            viewModel.openConversation(convId)
                                        },
                                        onBack = { activeOverlay = OverlayRoute.NONE }
                                    )
                                }

                                OverlayRoute.NONE -> {
                                    AnimatedContent(
                                        targetState = currentTab,
                                        transitionSpec = {
                                            (fadeIn(animationSpec = tween(180)) +
                                                scaleIn(initialScale = 0.985f, animationSpec = tween(180)))
                                                .togetherWith(fadeOut(animationSpec = tween(130)))
                                        },
                                        label = "mainTabContent"
                                    ) { tab ->
                                        when (tab) {
                                            MainTab.HOME -> {
                                                val unreadNotifCount = remember(incomingNotifications) {
                                                    incomingNotifications.count { !it.read }
                                                }
                                                val activeTargetPostId = notificationTargetPostId ?: pendingPostDeepLinkId
                                                HomeScreen(
                                                    profile = profile,
                                                    postsState = postsState,
                                                    allLikes = allLikes,
                                                    savedPosts = savedPosts,
                                                    userReports = userReports,
                                                    allComments = allComments,
                                                    allFollows = allFollows,
                                                    followingEntries = followingEntries,
                                                    registeredUsers = registeredUsers,
                                                    collaborationRequests = collaborationRequests,
                                                    activeStories = activeStories,
                                                    viewedStoryIds = viewedStoryIds,
                                                    isSavingStory = isSaving,
                                                    unreadNotificationsCount = unreadNotifCount,
                                                    isRefreshing = isRefreshingFeed,
                                                    onRefreshFeed = { viewModel.refreshFeed() },
                                                    onOpenNotifications = { activeOverlay = OverlayRoute.NOTIFICATIONS },
                                                    initialDeepLinkPostId = activeTargetPostId,
                                                    onConsumeDeepLinkPost = {
                                                        notificationTargetPostId = null
                                                        onConsumePostDeepLink()
                                                    },
                                                    onRespondCollabRequest = { req, accept ->
                                                        viewModel.respondToCollaborationRequest(req, accept)
                                                    },
                                                    onPublishStory = { imageJpegBytes, fallbackBase64, caption, locationTag, onComplete ->
                                                        viewModel.publishStory(
                                                            currentProfile = profile,
                                                            imageJpegBytes = imageJpegBytes,
                                                            fallbackBase64 = fallbackBase64,
                                                            caption = caption,
                                                            locationTag = locationTag,
                                                            onComplete = onComplete
                                                        )
                                                    },
                                                    onDeleteStory = { storyId ->
                                                        viewModel.deleteStory(storyId)
                                                    },
                                                    onMarkStoryViewed = { story ->
                                                        viewModel.markStoryViewed(story, profile)
                                                    },
                                                    observeStoryViews = { storyId ->
                                                        viewModel.observeStoryViews(storyId)
                                                    },
                                                    onNavigateSearch = { currentTab = MainTab.SEARCH },
                                                    onNavigateUpload = { currentTab = MainTab.UPLOAD },
                                                    onOpenUserProfile = openUserProfile,
                                                    onToggleLike = { post -> viewModel.toggleLike(post) },
                                                    onToggleSave = { post -> viewModel.toggleSavePost(post) },
                                                    onReportPost = { post, reason, details ->
                                                        viewModel.reportPost(post, profile, reason, details)
                                                    },
                                                    onToggleFollow = { targetUserId ->
                                                        viewModel.toggleFollow(targetUserId)
                                                    },
                                                    observePostComments = { postId ->
                                                        viewModel.observePostComments(postId)
                                                    },
                                                    onAddComment = { post, text ->
                                                        viewModel.addComment(post, profile, text)
                                                    },
                                                    onDeleteComment = { comment ->
                                                        viewModel.deleteComment(comment.postId, comment.id)
                                                    },
                                                    onDeletePost = { post ->
                                                        viewModel.deletePost(post)
                                                    }
                                                )
                                            }

                                            MainTab.SEARCH -> {
                                                SearchScreen(
                                                    currentProfile = profile,
                                                    registeredUsersState = registeredUsersUiState,
                                                    allFollows = allFollows,
                                                    viewModel = viewModel,
                                                    onOpenUserProfile = openUserProfile,
                                                    onToggleFollow = { targetUserId ->
                                                        viewModel.toggleFollow(targetUserId)
                                                    },
                                                    onMessageUser = { peerProfile ->
                                                        viewModel.startOrOpenDirectConversation(
                                                            currentProfile = profile,
                                                            peerProfile = peerProfile,
                                                            onReady = {
                                                                currentTab = MainTab.MESSAGES
                                                            }
                                                        )
                                                    },
                                                    onBackToHome = { currentTab = MainTab.HOME }
                                                )
                                            }

                                            MainTab.UPLOAD -> {
                                                UploadScreen(
                                                    profile = profile,
                                                    viewModel = viewModel,
                                                    onBackToHome = { currentTab = MainTab.HOME }
                                                )
                                            }

                                            MainTab.MESSAGES -> {
                                                MessagesScreen(
                                                    currentProfile = profile,
                                                    viewModel = viewModel,
                                                    onOpenUserProfile = openUserProfile,
                                                    onNavigateSearch = { currentTab = MainTab.SEARCH },
                                                    onBackToHome = { currentTab = MainTab.HOME }
                                                )
                                            }

                                            MainTab.PROFILE -> {
                                                val targetProfile = remember(
                                                    inspectedProfileUserId,
                                                    registeredUsers,
                                                    profile
                                                ) {
                                                    if (inspectedProfileUserId == null || inspectedProfileUserId == profile.userId) {
                                                        profile
                                                    } else {
                                                        registeredUsers.firstOrNull { it.userId == inspectedProfileUserId }
                                                            ?: profile
                                                    }
                                                }

                                                ProfileScreen(
                                                    loggedInProfile = profile,
                                                    targetProfile = targetProfile,
                                                    postsState = postsState,
                                                    allLikes = allLikes,
                                                    savedPosts = savedPosts,
                                                    userReports = userReports,
                                                    allComments = allComments,
                                                    allFollows = allFollows,
                                                    registeredUsers = registeredUsers,
                                                    collaborationRequests = collaborationRequests,
                                                    activeStories = activeStories,
                                                    viewedStoryIds = viewedStoryIds,
                                                    viewModel = viewModel,
                                                    onOpenEditProfile = { activeOverlay = OverlayRoute.EDIT_PROFILE },
                                                    onOpenSettings = { activeOverlay = OverlayRoute.SETTINGS },
                                                    onToggleLike = { post -> viewModel.toggleLike(post) },
                                                    onToggleSave = { post -> viewModel.toggleSavePost(post) },
                                                    onReportPost = { post, reason, details ->
                                                        viewModel.reportPost(post, profile, reason, details)
                                                    },
                                                    onAddComment = { post, text ->
                                                        viewModel.addComment(post, profile, text)
                                                    },
                                                    onDeleteComment = { comment ->
                                                        viewModel.deleteComment(comment.postId, comment.id)
                                                    },
                                                    onDeletePost = { post ->
                                                        viewModel.deletePost(post)
                                                    },
                                                    onToggleFollow = { targetUserId ->
                                                        viewModel.toggleFollow(targetUserId)
                                                    },
                                                    onMessageUser = { peerProfile ->
                                                        viewModel.startOrOpenDirectConversation(
                                                            currentProfile = profile,
                                                            peerProfile = peerProfile,
                                                            onReady = {
                                                                currentTab = MainTab.MESSAGES
                                                            }
                                                        )
                                                    },
                                                    onOpenUserProfile = openUserProfile,
                                                    onBack = {
                                                        if (inspectedProfileUserId != null) {
                                                            inspectedProfileUserId = null
                                                        } else {
                                                            currentTab = MainTab.HOME
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // 5-Tab Bottom Navigation Bar: 1. Home, 2. Search, 3. Upload (+), 4. Messages, 5. Profile
                                    val unreadMessagesCount = remember(conversationsState, profile.userId) {
                                        (conversationsState as? UiState.Success)?.data
                                            ?.sumOf { it.unreadCountFor(profile.userId).coerceAtLeast(0) }
                                            ?: 0
                                    }
                                    Box(
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    ) {
                                        LuminaBottomNavigationBar(
                                            currentTab = currentTab,
                                            unreadMessagesCount = unreadMessagesCount,
                                            onSelectTab = { newTab ->
                                                if (newTab != MainTab.MESSAGES) {
                                                    viewModel.closeConversation()
                                                }
                                                if (newTab == MainTab.PROFILE) {
                                                    inspectedProfileUserId = null
                                                }
                                                currentTab = newTab
                                            }
                                        )
                                    }
                                }
                            }

                            // Top Floating Status Banner (follows Device Light/Dark Theme)
                            AnimatedVisibility(
                                visible = statusBanner != null,
                                enter = slideInVertically() + fadeIn(),
                                exit = slideOutVertically() + fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(16.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colorScheme.inverseSurface,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = 0.8.dp,
                                            color = colorScheme.outline.copy(alpha = 0.4f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable { viewModel.clearBanner() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = statusBanner.orEmpty(),
                                            color = colorScheme.inverseOnSurface,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { viewModel.clearBanner() }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Dismiss",
                                                tint = colorScheme.inverseOnSurface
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
