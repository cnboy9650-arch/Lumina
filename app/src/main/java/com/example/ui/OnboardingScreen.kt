package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ImageUtils
import com.example.data.LuminaRepository
import com.example.data.UserProfile
import com.example.ui.theme.LuminaEmerald
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    profile: UserProfile,
    viewModel: LuminaViewModel
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val usernameStatus by viewModel.usernameStatus.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()

    val isUsernameStep = profile.onboardingStep <= 1
    val requiresPasswordSetup = profile.passwordHash.isBlank()
    val stepIndex = if (isUsernameStep) 1 else 2
    val animatedProgress by animateFloatAsState(
        targetValue = stepIndex / 2f,
        label = "onboardingProgress"
    )

    var usernameInput by remember(profile.username) { mutableStateOf(profile.username) }
    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var bioInput by remember(profile.bio) { mutableStateOf(profile.bio) }
    var selectedAvatar by remember(profile.avatarBase64) { mutableStateOf(profile.avatarBase64) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bitmap = ImageUtils.loadBitmapFromUri(context, uri, maxDimension = 1280)
                if (bitmap != null) {
                    pendingCropBitmap = bitmap
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val uri = cameraTempUri
        if (captured && uri != null) {
            scope.launch {
                val bitmap = ImageUtils.loadBitmapFromUri(context, uri, maxDimension = 1280)
                if (bitmap != null) {
                    pendingCropBitmap = bitmap
                }
            }
        }
    }

    LaunchedEffect(isUsernameStep) {
        if (isUsernameStep && usernameInput.isNotBlank()) {
            viewModel.onUsernameInputChanged(usernameInput)
        }
    }

    val passwordValid = !requiresPasswordSetup || (passwordInput.length >= 6 && passwordInput == confirmPasswordInput)
    val canProceedStep1 = !isSaving &&
        usernameStatus == UsernameCheckStatus.AVAILABLE &&
        !LuminaRepository.hasInvalidWhitespace(usernameInput) &&
        passwordValid

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Step $stepIndex of 2",
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = if (isUsernameStep) "Account Setup" else "Profile Details",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .height(5.dp)
                    .clip(CircleShape),
                color = colorScheme.primary,
                trackColor = colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(28.dp))

            AnimatedContent(
                targetState = isUsernameStep,
                transitionSpec = {
                    (slideInHorizontally { width -> width } + fadeIn()) togetherWith
                        (slideOutHorizontally { width -> -width } + fadeOut())
                },
                label = "onboardingStepTransition"
            ) { onUsernameStep ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (onUsernameStep) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AlternateEmail,
                                contentDescription = "Username",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = if (requiresPasswordSetup) "Create Your Account" else "Choose Your Username",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = if (requiresPasswordSetup) {
                                "Choose a username and password."
                            } else {
                                "Choose a unique username."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = {
                                usernameInput = it
                                viewModel.onUsernameInputChanged(it)
                            },
                            label = { Text("Username") },
                            placeholder = { Text("e.g. alex_studio") },
                            prefix = { Text("@") },
                            isError = usernameStatus == UsernameCheckStatus.HAS_SPACES ||
                                usernameStatus == UsernameCheckStatus.TAKEN ||
                                usernameStatus == UsernameCheckStatus.INVALID,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                imeAction = if (requiresPasswordSetup) ImeAction.Next else ImeAction.Done
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                unfocusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            trailingIcon = {
                                when (usernameStatus) {
                                    UsernameCheckStatus.CHECKING -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                    UsernameCheckStatus.AVAILABLE -> {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Available",
                                            tint = LuminaEmerald
                                        )
                                    }
                                    UsernameCheckStatus.TAKEN,
                                    UsernameCheckStatus.HAS_SPACES,
                                    UsernameCheckStatus.INVALID -> {
                                        Icon(
                                            imageVector = Icons.Filled.Error,
                                            contentDescription = "Unavailable",
                                            tint = colorScheme.error
                                        )
                                    }
                                    UsernameCheckStatus.IDLE -> {}
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_username_input")
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        when (usernameStatus) {
                            UsernameCheckStatus.AVAILABLE -> {
                                Text(
                                    text = "Username is available",
                                    color = LuminaEmerald,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            UsernameCheckStatus.HAS_SPACES -> {
                                Text(
                                    text = "Spaces are not allowed in username.",
                                    color = colorScheme.error,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            UsernameCheckStatus.TAKEN -> {
                                Text(
                                    text = "This username is already taken.",
                                    color = colorScheme.error,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            UsernameCheckStatus.INVALID -> {
                                Text(
                                    text = "Use 3–30 letters, numbers, underscores (_), or hyphens (-).",
                                    color = colorScheme.error,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                            UsernameCheckStatus.CHECKING -> {
                                Text(
                                    text = "Checking availability...",
                                    color = colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            UsernameCheckStatus.IDLE -> {}
                        }

                        if (requiresPasswordSetup) {
                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("Create Password") },
                                placeholder = { Text("Minimum 6 characters") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, contentDescription = "Password")
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    unfocusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_password_input")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = confirmPasswordInput,
                                onValueChange = { confirmPasswordInput = it },
                                label = { Text("Confirm Password") },
                                placeholder = { Text("Re-enter your password") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, contentDescription = "Confirm Password")
                                },
                                isError = confirmPasswordInput.isNotEmpty() && confirmPasswordInput != passwordInput,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    unfocusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_confirm_password_input")
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            if (passwordInput.isNotEmpty() && passwordInput.length < 6) {
                                Text(
                                    text = "Password must be at least 6 characters.",
                                    color = colorScheme.error,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            } else if (confirmPasswordInput.isNotEmpty() && confirmPasswordInput != passwordInput) {
                                Text(
                                    text = "Passwords do not match.",
                                    color = colorScheme.error,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = {
                                val pwHash = if (requiresPasswordSetup) {
                                    LuminaRepository.hashPasswordOnly(passwordInput)
                                } else {
                                    null
                                }
                                viewModel.saveOnboardingUsername(
                                    rawUsername = usernameInput,
                                    currentProfile = profile,
                                    passwordHash = pwHash
                                )
                            },
                            enabled = canProceedStep1,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.primary,
                                contentColor = colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("onboarding_username_continue")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Next",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Complete Your Profile",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Add a photo, name, and bio.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(22.dp))

                        Box(
                            modifier = Modifier
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("onboarding_pick_avatar_button"),
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            LuminaAvatar(
                                avatarData = selectedAvatar,
                                displayName = nameInput.ifBlank { profile.username },
                                size = 104.dp,
                                showBorderRing = true
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primary)
                                    .border(2.5.dp, colorScheme.background, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Upload Photo",
                                    tint = colorScheme.onPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Gallery",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val uri = ImageUtils.createCameraTempUri(context)
                                    cameraTempUri = uri
                                    cameraLauncher.launch(uri)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("onboarding_camera_avatar_button")
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Camera",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Display Name") },
                            placeholder = { Text("Enter your display name") },
                            leadingIcon = {
                                Icon(Icons.Filled.Person, contentDescription = "Name")
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                unfocusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_name_input")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = bioInput,
                            onValueChange = { bioInput = it },
                            label = { Text("Bio") },
                            placeholder = { Text("Write a short bio...") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                unfocusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_bio_input")
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = {
                                viewModel.saveOnboardingProfileDetails(
                                    displayName = nameInput,
                                    avatarBase64 = selectedAvatar,
                                    bio = bioInput,
                                    skip = false
                                )
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.primary,
                                contentColor = colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("onboarding_profile_complete")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Save & Continue",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        TextButton(
                            onClick = {
                                viewModel.saveOnboardingProfileDetails(
                                    displayName = "",
                                    avatarBase64 = "",
                                    bio = "",
                                    skip = true
                                )
                            },
                            enabled = !isSaving,
                            modifier = Modifier.testTag("onboarding_profile_skip")
                        ) {
                            Text(
                                text = "Skip for now",
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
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
                selectedAvatar = croppedBase64
                pendingCropBitmap = null
            }
        )
    }
}
