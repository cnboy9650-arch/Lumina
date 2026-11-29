package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ImageUtils
import com.example.data.LuminaRepository
import com.example.data.UserProfile
import com.example.ui.theme.LuminaEmerald
import kotlinx.coroutines.launch

/**
 * Edit Profile Screen:
 * - Pure Device Light/Dark Material 3 theme.
 * - Supports both Camera & Gallery profile photo capture with 60fps finger-pan/pinch 1:1 cropping.
 * - Enforces strict no-spaces username validation.
 * - Zero vertical text wrapping across all buttons and headers.
 */
@Composable
fun EditProfileScreen(
    profile: UserProfile,
    viewModel: LuminaViewModel,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val usernameStatus by viewModel.usernameStatus.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()

    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var username by remember(profile.username) { mutableStateOf(profile.username) }
    var bio by remember(profile.bio) { mutableStateOf(profile.bio) }
    var avatarBase64 by remember(profile.avatarBase64) { mutableStateOf(profile.avatarBase64) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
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

    val cameraLauncher = rememberLauncherForActivityResult(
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

    val launchCamera = {
        val tempUri = ImageUtils.createCameraTempUri(context)
        if (tempUri != null) {
            cameraTempUri = tempUri
            cameraLauncher.launch(tempUri)
        } else {
            viewModel.showBanner("Could not open camera.")
        }
    }

    LaunchedEffect(Unit) {
        if (username.isNotBlank()) {
            viewModel.onUsernameInputChanged(username)
        }
    }

    val hasSpacesInUsername = remember(username) {
        LuminaRepository.hasInvalidWhitespace(username)
    }

    val isUsernameValidToSave = remember(username, profile.username, usernameStatus, hasSpacesInUsername) {
        if (hasSpacesInUsername) {
            false
        } else {
            val normNew = LuminaRepository.normalizeUsername(username)
            val normOld = LuminaRepository.normalizeUsername(profile.username)
            normNew.isBlank() ||
                (normNew == normOld && normNew.isNotBlank()) ||
                usernameStatus == UsernameCheckStatus.AVAILABLE
        }
    }

    val hasUnsavedChanges = remember(
        displayName,
        username,
        bio,
        avatarBase64,
        profile
    ) {
        displayName.trim() != profile.displayName.trim() ||
            LuminaRepository.normalizeUsername(username) != LuminaRepository.normalizeUsername(profile.username) ||
            bio.trim() != profile.bio.trim() ||
            avatarBase64 != profile.avatarBase64
    }

    val triggerSaveProfile = {
        if (!hasSpacesInUsername) {
            viewModel.saveEditedProfile(
                currentProfile = profile,
                newDisplayName = displayName,
                newUsername = username,
                newBio = bio,
                newAvatarBase64 = avatarBase64,
                onComplete = onClose
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .testTag("edit_profile_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("edit_profile_cancel_button")
                ) {
                    Text(
                        text = "Cancel",
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Edit Profile",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasUnsavedChanges) {
                        Text(
                            text = "Unsaved changes",
                            color = colorScheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Button(
                    onClick = triggerSaveProfile,
                    enabled = !isSaving && isUsernameValidToSave,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("edit_profile_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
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
        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.5f))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 18.dp)
                .padding(bottom = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Live Profile Picture & Bio Preview Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colorScheme.outline, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("edit_profile_pick_photo_box"),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        LuminaAvatar(
                            avatarData = avatarBase64,
                            displayName = displayName.ifBlank { username.ifBlank { "User" } },
                            size = 104.dp,
                            showBorderRing = true
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary)
                                .border(2.dp, colorScheme.surface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "Change Profile Photo",
                                tint = colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = displayName.ifBlank { username.ifBlank { "Your Display Name" } },
                        color = colorScheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "@${LuminaRepository.normalizeUsername(username).ifBlank { "username" }}",
                        color = colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = bio,
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = launchCamera,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("edit_profile_camera_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Camera",
                                color = colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("edit_profile_upload_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Gallery",
                                color = colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (avatarBase64.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = { avatarBase64 = "" },
                            modifier = Modifier.testTag("edit_profile_remove_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Remove Photo",
                                color = colorScheme.error,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // 2. Editable Profile Fields Card (Display Name, Username, Bio)
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colorScheme.outline, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Profile",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )

                    // Display Name Field
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 80) displayName = it },
                        label = { Text("Display Name") },
                        placeholder = { Text("Enter your display name") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.PersonOutline,
                                contentDescription = null,
                                tint = colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            if (displayName.isNotBlank()) {
                                IconButton(onClick = { displayName = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear display name",
                                        tint = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        supportingText = {
                            Text(
                                text = "${displayName.length}/80 characters",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_display_name_input")
                    )

                    // Username Field (strictly blocks spaces)
                    OutlinedTextField(
                        value = username,
                        onValueChange = {
                            username = it
                            viewModel.onUsernameInputChanged(it)
                        },
                        label = { Text("Username") },
                        prefix = {
                            Text(
                                text = "@",
                                color = colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        isError = hasSpacesInUsername ||
                            usernameStatus == UsernameCheckStatus.HAS_SPACES ||
                            usernameStatus == UsernameCheckStatus.TAKEN ||
                            usernameStatus == UsernameCheckStatus.INVALID,
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        trailingIcon = {
                            when (usernameStatus) {
                                UsernameCheckStatus.CHECKING -> CircularProgressIndicator(
                                    Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = colorScheme.primary
                                )
                                UsernameCheckStatus.AVAILABLE -> Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "Available",
                                    tint = LuminaEmerald
                                )
                                UsernameCheckStatus.HAS_SPACES,
                                UsernameCheckStatus.TAKEN,
                                UsernameCheckStatus.INVALID -> Icon(
                                    Icons.Filled.Error,
                                    contentDescription = "Unavailable",
                                    tint = colorScheme.error
                                )
                                UsernameCheckStatus.IDLE -> {}
                            }
                        },
                        supportingText = {
                            when {
                                hasSpacesInUsername || usernameStatus == UsernameCheckStatus.HAS_SPACES -> Text(
                                    text = "Spaces are not allowed in username.",
                                    color = colorScheme.error
                                )
                                usernameStatus == UsernameCheckStatus.AVAILABLE -> Text(
                                    text = "Username is available",
                                    color = LuminaEmerald
                                )
                                usernameStatus == UsernameCheckStatus.TAKEN -> Text(
                                    text = "This username is already taken",
                                    color = colorScheme.error
                                )
                                usernameStatus == UsernameCheckStatus.INVALID -> Text(
                                    text = "3–30 letters, numbers, underscores, or hyphens (no spaces)",
                                    color = colorScheme.error
                                )
                                else -> {}
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_username_input")
                    )

                    // Bio Field
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { if (it.length <= 300) bio = it },
                        label = { Text("Bio") },
                        placeholder = { Text("Write a short bio about yourself...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = colorScheme.primary
                            )
                        },
                        supportingText = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = "${bio.length}/300",
                                    color = if (bio.length >= 280) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                        },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_bio_input")
                    )
                }
            }

            // 3. Primary Full-Width Save Changes Button
            Button(
                onClick = triggerSaveProfile,
                enabled = !isSaving && isUsernameValidToSave,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("edit_profile_bottom_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Saving...", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                } else {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Save Changes",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    val cropBmp = pendingCropBitmap
    if (cropBmp != null) {
        ProfilePictureCropDialog(
            sourceBitmap = cropBmp,
            onDismiss = { pendingCropBitmap = null },
            onSaveCroppedBase64 = { croppedBase64 ->
                avatarBase64 = croppedBase64
                pendingCropBitmap = null
            }
        )
    }
}
