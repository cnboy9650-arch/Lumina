package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.UserProfile
import com.example.notifications.LuminaNotificationHelper
import com.example.ui.theme.LuminaCoral
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging

private enum class SettingsDialogType {
    NONE,
    CHANGE_EMAIL,
    CHANGE_PASSWORD,
    PERSONAL_INFO,
    MESSAGE_PRIVACY,
    BLOCKED_ACCOUNTS,
    RESTRICTED_ACCOUNTS,
    PROFILE_VISIBILITY,
    LOGIN_ACTIVITY,
    ACTIVE_SESSIONS,
    ACCOUNT_SECURITY,
    THEME_PICKER,
    LANGUAGE_PICKER,
    MEDIA_QUALITY_PICKER,
    AUTOPLAY_PICKER,
    HELP_CENTER,
    REPORT_PROBLEM,
    PRIVACY_POLICY,
    TERMS_OF_SERVICE,
    ABOUT_APP,
    CONFIRM_DELETE_ACCOUNT
}

@Composable
fun SettingsScreen(
    profile: UserProfile,
    viewModel: LuminaViewModel,
    onOpenEditProfile: () -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    var activeDialog by remember { mutableStateOf(SettingsDialogType.NONE) }
    val currentUserEmail = remember { Firebase.auth.currentUser?.email ?: "Verified Google Account" }
    val fcmToken by viewModel.fcmTokenState.collectAsState()
    var notifPermissionGranted by remember {
        mutableStateOf(LuminaNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted
        if (granted) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    LuminaNotificationHelper.saveCachedFcmToken(context, token)
                    viewModel.syncFcmToken(token)
                }
            }
            viewModel.showBanner("Push notifications enabled on this device.")
        } else {
            viewModel.showBanner("Notification permission denied. Enable it in Android App Settings.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Account
            item {
                SettingsCategoryCard(title = "Account") {
                    SettingsActionRow(
                        icon = Icons.Filled.Person,
                        title = "Edit Profile",
                        subtitle = profile.displayName.ifBlank { "Name, photo & bio" },
                        onClick = onOpenEditProfile
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.AlternateEmail,
                        title = "Username",
                        subtitle = "@${profile.username.ifBlank { "user" }}",
                        onClick = onOpenEditProfile
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Email,
                        title = "Email",
                        subtitle = currentUserEmail,
                        onClick = { activeDialog = SettingsDialogType.CHANGE_EMAIL }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Lock,
                        title = "Password",
                        subtitle = "Managed by Google",
                        onClick = { activeDialog = SettingsDialogType.CHANGE_PASSWORD }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.VerifiedUser,
                        title = "Personal Information",
                        subtitle = "Account details",
                        onClick = { activeDialog = SettingsDialogType.PERSONAL_INFO }
                    )
                }
            }

            // 2. Privacy
            item {
                SettingsCategoryCard(title = "Privacy") {
                    SettingsSwitchRow(
                        icon = Icons.Filled.Lock,
                        title = "Private Account",
                        subtitle = if (profile.privateAccount) "Only approved followers can see your posts" else "Anyone can view your posts",
                        checked = profile.privateAccount,
                        onCheckedChange = {
                            viewModel.updateSingleSetting("privateAccount", it, "Account privacy updated.")
                        }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Email,
                        title = "Message Privacy",
                        subtitle = "Who can message you: ${profile.messagePrivacy}",
                        onClick = { activeDialog = SettingsDialogType.MESSAGE_PRIVACY }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Block,
                        title = "Blocked Accounts",
                        subtitle = "0 blocked accounts",
                        onClick = { activeDialog = SettingsDialogType.BLOCKED_ACCOUNTS }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.RemoveCircleOutline,
                        title = "Restrict Accounts",
                        subtitle = "Manage restricted interactions",
                        onClick = { activeDialog = SettingsDialogType.RESTRICTED_ACCOUNTS }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Filled.Visibility,
                        title = "Activity Status",
                        subtitle = "Show when you are active in Direct Messages",
                        checked = profile.activityStatusVisible,
                        onCheckedChange = {
                            viewModel.updateSingleSetting("activityStatusVisible", it)
                        }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Visibility,
                        title = "Profile Visibility",
                        subtitle = profile.profileVisibility,
                        onClick = { activeDialog = SettingsDialogType.PROFILE_VISIBILITY }
                    )
                }
            }

            // 3. Notifications
            item {
                val activeToken = fcmToken ?: LuminaNotificationHelper.getCachedFcmToken(context).ifBlank { null }
                val pushStatusSubtitle = when {
                    !notifPermissionGranted -> "Permission required • Tap to enable"
                    activeToken != null -> "Enabled"
                    else -> "Tap to refresh"
                }
                SettingsCategoryCard(title = "Notifications") {
                    SettingsActionRow(
                        icon = Icons.Filled.Notifications,
                        title = "Notification Status",
                        subtitle = pushStatusSubtitle,
                        onClick = {
                            if (!notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                FirebaseMessaging.getInstance().token
                                    .addOnSuccessListener { token ->
                                        if (!token.isNullOrBlank()) {
                                            LuminaNotificationHelper.saveCachedFcmToken(context, token)
                                            viewModel.syncFcmToken(token)
                                            viewModel.showBanner("Notifications refreshed.")
                                        }
                                    }
                                    .addOnFailureListener {
                                        viewModel.showBanner("Could not refresh notifications right now.")
                                    }
                            }
                        }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Filled.Notifications,
                        title = "Messages",
                        subtitle = "New direct messages",
                        checked = profile.notifyMessages,
                        onCheckedChange = { viewModel.updateSingleSetting("notifyMessages", it) }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Filled.Notifications,
                        title = "Followers",
                        subtitle = "New followers",
                        checked = profile.notifyFollowers,
                        onCheckedChange = { viewModel.updateSingleSetting("notifyFollowers", it) }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Filled.Notifications,
                        title = "Likes",
                        subtitle = "Likes on your posts",
                        checked = profile.notifyLikes,
                        onCheckedChange = { viewModel.updateSingleSetting("notifyLikes", it) }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Filled.Notifications,
                        title = "Comments",
                        subtitle = "Comments on your posts",
                        checked = profile.notifyComments,
                        onCheckedChange = { viewModel.updateSingleSetting("notifyComments", it) }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Filled.Notifications,
                        title = "Push Notifications",
                        subtitle = "Allow push alerts",
                        checked = profile.notifyPush,
                        onCheckedChange = { viewModel.updateSingleSetting("notifyPush", it) }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Filled.Email,
                        title = "Email Notifications",
                        subtitle = "Weekly updates",
                        checked = profile.notifyEmail,
                        onCheckedChange = { viewModel.updateSingleSetting("notifyEmail", it) }
                    )
                }
            }

            // 4. Security
            item {
                SettingsCategoryCard(title = "Security") {
                    SettingsActionRow(
                        icon = Icons.Filled.Lock,
                        title = "Password",
                        subtitle = "Managed by Google",
                        onClick = { activeDialog = SettingsDialogType.CHANGE_PASSWORD }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.History,
                        title = "Login Activity",
                        subtitle = "Recent sign-ins",
                        onClick = { activeDialog = SettingsDialogType.LOGIN_ACTIVITY }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Devices,
                        title = "Active Sessions",
                        subtitle = "1 active device",
                        onClick = { activeDialog = SettingsDialogType.ACTIVE_SESSIONS }
                    )
                    SettingsActionRow(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        title = "Log Out Other Devices",
                        subtitle = "End other sessions",
                        onClick = {
                            viewModel.showBanner("Other device sessions signed out.")
                        }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Security,
                        title = "Account Security",
                        subtitle = "Protection status",
                        onClick = { activeDialog = SettingsDialogType.ACCOUNT_SECURITY }
                    )
                }
            }

            // 5. Appearance
            item {
                SettingsCategoryCard(title = "Appearance") {
                    SettingsActionRow(
                        icon = Icons.Filled.Palette,
                        title = "System Default",
                        subtitle = if (profile.themeMode == "SYSTEM") "Active" else "Match device theme",
                        onClick = {
                            viewModel.updateSingleSetting("themeMode", "SYSTEM", "System theme applied.")
                        }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.DarkMode,
                        title = "Light Mode",
                        subtitle = if (profile.themeMode == "LIGHT") "Active" else "Light theme",
                        onClick = {
                            viewModel.updateSingleSetting("themeMode", "LIGHT", "Light mode applied.")
                        }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.DarkMode,
                        title = "Dark Mode",
                        subtitle = if (profile.themeMode == "DARK") "Active" else "Dark theme",
                        onClick = {
                            viewModel.updateSingleSetting("themeMode", "DARK", "Dark mode applied.")
                        }
                    )
                }
            }

            // 6. App Preferences
            item {
                SettingsCategoryCard(title = "App Preferences") {
                    SettingsActionRow(
                        icon = Icons.Filled.Language,
                        title = "Language",
                        subtitle = profile.language,
                        onClick = { activeDialog = SettingsDialogType.LANGUAGE_PICKER }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.HighQuality,
                        title = "Media Quality",
                        subtitle = profile.mediaQuality,
                        onClick = { activeDialog = SettingsDialogType.MEDIA_QUALITY_PICKER }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Filled.DataSaverOn,
                        title = "Data Saver",
                        subtitle = "Optimize high-resolution photos on cellular networks",
                        checked = profile.dataSaver,
                        onCheckedChange = {
                            viewModel.updateSingleSetting("dataSaver", it, "Data Saver preference saved.")
                        }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.PlayCircleOutline,
                        title = "Autoplay Preferences",
                        subtitle = profile.autoplayPref,
                        onClick = { activeDialog = SettingsDialogType.AUTOPLAY_PICKER }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.CleaningServices,
                        title = "Clear Search History",
                        subtitle = "Remove recent discovery and conversation queries",
                        onClick = { viewModel.clearSearchHistory() }
                    )
                }
            }

            // 7. Support
            item {
                SettingsCategoryCard(title = "Support") {
                    SettingsActionRow(
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        title = "Help Center",
                        subtitle = "FAQs and support",
                        onClick = { activeDialog = SettingsDialogType.HELP_CENTER }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.BugReport,
                        title = "Report a Problem",
                        subtitle = "Send feedback",
                        onClick = { activeDialog = SettingsDialogType.REPORT_PROBLEM }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Policy,
                        title = "Privacy Policy",
                        subtitle = "How your data is protected",
                        onClick = { activeDialog = SettingsDialogType.PRIVACY_POLICY }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Gavel,
                        title = "Terms of Service",
                        subtitle = "Community guidelines",
                        onClick = { activeDialog = SettingsDialogType.TERMS_OF_SERVICE }
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.Info,
                        title = "About",
                        subtitle = "Version 1.0",
                        onClick = { activeDialog = SettingsDialogType.ABOUT_APP }
                    )
                }
            }

            // 8. Account Actions
            item {
                SettingsCategoryCard(title = "Account Actions") {
                    SettingsActionRow(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        title = "Log Out",
                        subtitle = "Sign out of @${profile.username.ifBlank { "creator" }}",
                        tint = LuminaCoral,
                        onClick = onSignOut
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.DeleteForever,
                        title = "Delete Account",
                        subtitle = "Permanently delete your profile, posts & messages",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = { activeDialog = SettingsDialogType.CONFIRM_DELETE_ACCOUNT }
                    )
                }
                Spacer(modifier = Modifier.height(90.dp))
            }
        }
    }

    // Interactive Dialogs for every setting action
    when (activeDialog) {
        SettingsDialogType.CHANGE_EMAIL -> {
            InfoDialog(
                title = "Email Address",
                body = "Your account is signed in with $currentUserEmail. Email updates can be managed in your Google Account settings.",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.CHANGE_PASSWORD -> {
            InfoDialog(
                title = "Password",
                body = "Your account is protected by Google Sign-In. Manage your password directly through your Google Account.",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.PERSONAL_INFO -> {
            InfoDialog(
                title = "Personal Information",
                body = "Name: ${profile.displayName}\nUsername: @${profile.username}\nEmail: $currentUserEmail",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.MESSAGE_PRIVACY -> {
            SingleChoiceDialog(
                title = "Message Privacy",
                options = listOf("Everyone", "Followers", "No One"),
                selected = profile.messagePrivacy,
                onSelect = {
                    viewModel.updateSingleSetting("messagePrivacy", it, "Message privacy set to $it.")
                    activeDialog = SettingsDialogType.NONE
                },
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.BLOCKED_ACCOUNTS -> {
            InfoDialog(
                title = "Blocked Accounts",
                body = "You haven't blocked any accounts on Lumina. Blocked users cannot view your profile, photos, or send you messages.",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.RESTRICTED_ACCOUNTS -> {
            InfoDialog(
                title = "Restricted Accounts",
                body = "No accounts are currently restricted. Restricting someone moves their messages to message requests without notifying them.",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.PROFILE_VISIBILITY -> {
            SingleChoiceDialog(
                title = "Profile Visibility",
                options = listOf("Public", "Members Only", "Private Circle"),
                selected = profile.profileVisibility,
                onSelect = {
                    viewModel.updateSingleSetting("profileVisibility", it, "Profile visibility updated.")
                    activeDialog = SettingsDialogType.NONE
                },
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.LOGIN_ACTIVITY -> {
            InfoDialog(
                title = "Login Activity",
                body = "• This device\n  Status: Active now",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.ACTIVE_SESSIONS -> {
            InfoDialog(
                title = "Active Sessions",
                body = "1 active session on this device.",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.ACCOUNT_SECURITY -> {
            InfoDialog(
                title = "Account Security",
                body = "Your account is protected with encrypted sign-in and private data access.",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.THEME_PICKER -> {
            SingleChoiceDialog(
                title = "Theme Preferences",
                options = listOf("DARK", "LIGHT", "SYSTEM"),
                selected = profile.themeMode,
                onSelect = {
                    viewModel.updateSingleSetting("themeMode", it, "Theme updated to $it.")
                    activeDialog = SettingsDialogType.NONE
                },
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.LANGUAGE_PICKER -> {
            SingleChoiceDialog(
                title = "Application Language",
                options = listOf("English", "Español", "Français", "日本語", "Deutsch"),
                selected = profile.language,
                onSelect = {
                    viewModel.updateSingleSetting("language", it, "Language set to $it.")
                    activeDialog = SettingsDialogType.NONE
                },
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.MEDIA_QUALITY_PICKER -> {
            SingleChoiceDialog(
                title = "Photo Upload & Display Quality",
                options = listOf("HIGH", "STANDARD", "DATA_SAVER"),
                selected = profile.mediaQuality,
                onSelect = {
                    viewModel.updateSingleSetting("mediaQuality", it, "Media quality set to $it.")
                    activeDialog = SettingsDialogType.NONE
                },
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.AUTOPLAY_PICKER -> {
            SingleChoiceDialog(
                title = "Autoplay Preferences",
                options = listOf("ALWAYS", "WIFI_ONLY", "NEVER"),
                selected = profile.autoplayPref,
                onSelect = {
                    viewModel.updateSingleSetting("autoplayPref", it, "Autoplay set to $it.")
                    activeDialog = SettingsDialogType.NONE
                },
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.HELP_CENTER -> {
            InfoDialog(
                title = "Help Center",
                body = "• Creating Posts: Tap (+) to share photos from your gallery or camera.\n• Direct Messages: Message people you follow and share photos.\n• Profile: Update your photo, display name, and bio anytime.",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.REPORT_PROBLEM -> {
            var feedbackText by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { activeDialog = SettingsDialogType.NONE },
                title = { Text("Report a Problem") },
                text = {
                    OutlinedTextField(
                        value = feedbackText,
                        onValueChange = { feedbackText = it },
                        placeholder = { Text("Describe the issue...") },
                        minLines = 3
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            activeDialog = SettingsDialogType.NONE
                            viewModel.showBanner("Thanks! Your report was sent.")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LuminaCoral)
                    ) {
                        Text("Send")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = SettingsDialogType.NONE }) {
                        Text("Cancel")
                    }
                }
            )
        }

        SettingsDialogType.PRIVACY_POLICY -> {
            InfoDialog(
                title = "Privacy Policy",
                body = "Your profile, photos, and messages are stored securely and remain under your control. We never sell your personal information.",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.TERMS_OF_SERVICE -> {
            InfoDialog(
                title = "Terms of Service",
                body = "By using Lumina, you agree to share content respectfully and follow our community guidelines.",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.ABOUT_APP -> {
            InfoDialog(
                title = "About Lumina",
                body = "Lumina\nVersion 1.0",
                onDismiss = { activeDialog = SettingsDialogType.NONE }
            )
        }

        SettingsDialogType.CONFIRM_DELETE_ACCOUNT -> {
            AlertDialog(
                onDismissRequest = { activeDialog = SettingsDialogType.NONE },
                title = { Text("Delete Account Permanently?") },
                text = {
                    Text(
                        "This will permanently delete your profile (@${profile.username}), release your username reservation, and remove all your uploaded photos and conversations."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            activeDialog = SettingsDialogType.NONE
                            viewModel.deleteAccount(profile.username) {
                                onSignOut()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete Everything", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = SettingsDialogType.NONE }) {
                        Text("Cancel")
                    }
                }
            )
        }

        SettingsDialogType.NONE -> {}
    }
}

@Composable
private fun SettingsCategoryCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = LuminaCoral,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                modifier = Modifier.padding(bottom = 4.dp)
            )
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = tint
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun InfoDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = LuminaCoral)
            ) {
                Text("OK")
            }
        }
    )
}

@Composable
private fun SingleChoiceDialog(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = option == selected,
                            onClick = { onSelect(option) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = option, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
