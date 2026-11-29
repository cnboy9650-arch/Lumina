package com.example.ui

import android.app.Activity
import android.content.Context
import android.util.Log
import android.util.Patterns
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.LuminaRepository
import com.example.ui.theme.LuminaBlue
import com.example.ui.theme.LuminaCoral
import com.example.ui.theme.LuminaEmerald
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

const val AUTH_PREFS_NAME = "lumina_account_credentials"

private fun isValidWorkingEmail(email: String): Boolean {
    val trimmed = email.trim()
    if (trimmed.length < 6 || !trimmed.contains("@") || !trimmed.contains(".")) return false
    val domainPart = trimmed.substringAfterLast("@")
    val tld = domainPart.substringAfterLast(".", "")
    return Patterns.EMAIL_ADDRESS.matcher(trimmed).matches() && domainPart.length >= 4 && tld.length >= 2
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context as Activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun signOut(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("has_active_session", false)
                    .remove("active_identifier")
                    .remove("active_password_hash")
                    .commit()
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

enum class AuthFlowResultType {
    LOGIN_EXISTING,
    SIGNUP_WITH_EMAIL,
    GOOGLE_DIRECT_AUTO
}

@Composable
fun AuthScreen(
    onAuthSuccess: (identifier: String, passwordHash: String, flowType: AuthFlowResultType) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val prefs = remember { context.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE) }

    var isSignUpMode by remember { mutableStateOf(false) }
    var usernameOrEmailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var forgotSuccessMessage by remember { mutableStateOf<String?>(null) }

    val isEmailValidInSignUp = remember(usernameOrEmailInput) {
        isValidWorkingEmail(usernameOrEmailInput)
    }

    val completeSessionAndProceed: (String, String, AuthFlowResultType) -> Unit = { identifier, pwHash, flowType ->
        prefs.edit()
            .putBoolean("has_active_session", true)
            .putString("active_identifier", identifier)
            .putString("active_password_hash", pwHash)
            .putString("active_flow_type", flowType.name)
            .commit()
        onAuthSuccess(identifier, pwHash, flowType)
    }

    val handleCredentialsSubmit = {
        authError = null
        forgotSuccessMessage = null
        val rawInput = usernameOrEmailInput.trim()
        val rawPassword = passwordInput

        if (isSignUpMode) {
            if (!isValidWorkingEmail(rawInput)) {
                authError = "Please enter a valid email address (e.g. name@gmail.com)."
            } else if (rawPassword.length < 6) {
                authError = "Password must be at least 6 characters."
            } else {
                val emailKey = rawInput.lowercase()
                val pwHash = LuminaRepository.hashPasswordOnly(rawPassword)
                prefs.edit()
                    .putString("cred_$emailKey", pwHash)
                    .putString("last_signup_email", emailKey)
                    .commit()

                isLoading = true
                if (Firebase.auth.currentUser != null) {
                    isLoading = false
                    completeSessionAndProceed(emailKey, pwHash, AuthFlowResultType.SIGNUP_WITH_EMAIL)
                } else {
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            completeSessionAndProceed(emailKey, pwHash, AuthFlowResultType.SIGNUP_WITH_EMAIL)
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            authError = msg
                        },
                        scope = scope,
                        onAuthCancelled = {
                            isLoading = false
                            authError = "Please verify your session with Google to complete account creation."
                        }
                    )
                }
            }
        } else {
            val isEmailLogin = rawInput.contains("@") && rawInput.substringAfter("@").contains(".")
            if (!isEmailLogin && LuminaRepository.hasInvalidWhitespace(rawInput)) {
                authError = "Spaces are not allowed in username."
            } else {
                val cleanKey = if (isEmailLogin) {
                    rawInput.lowercase()
                } else {
                    LuminaRepository.normalizeUsername(rawInput)
                }
                if (cleanKey.length < 3) {
                    authError = "Please enter your username or email address."
                } else if (rawPassword.length < 6) {
                    authError = "Please enter your password (min 6 characters)."
                } else {
                    val pwHash = LuminaRepository.hashPasswordOnly(rawPassword)
                    val savedHash = prefs.getString("cred_$cleanKey", null)
                    if (savedHash != null && savedHash != pwHash) {
                        authError = "Incorrect password for $rawInput. Please try again."
                    } else {
                        prefs.edit().putString("cred_$cleanKey", pwHash).commit()
                        isLoading = true
                        if (Firebase.auth.currentUser != null) {
                            isLoading = false
                            completeSessionAndProceed(cleanKey, pwHash, AuthFlowResultType.LOGIN_EXISTING)
                        } else {
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    completeSessionAndProceed(cleanKey, pwHash, AuthFlowResultType.LOGIN_EXISTING)
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    authError = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                    authError = "Sign-in was cancelled."
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val handleDirectGoogleSignIn = {
        authError = null
        forgotSuccessMessage = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                val googleEmail = Firebase.auth.currentUser?.email.orEmpty().trim().lowercase()
                completeSessionAndProceed(googleEmail, "", AuthFlowResultType.GOOGLE_DIRECT_AUTO)
            },
            onAuthError = { msg ->
                isLoading = false
                authError = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LuminaBrandLogo(size = 76.dp)

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Lumina",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                AnimatedContent(
                    targetState = isSignUpMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "authModeSubtitle"
                ) { signUp ->
                    Text(
                        text = if (signUp) {
                            "Create your account"
                        } else {
                            "Sign in to continue"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = usernameOrEmailInput,
                    onValueChange = {
                        usernameOrEmailInput = it
                        authError = if (!isSignUpMode && !it.contains("@") && LuminaRepository.hasInvalidWhitespace(it)) {
                            "Spaces are not allowed in username."
                        } else {
                            null
                        }
                        forgotSuccessMessage = null
                    },
                    isError = !isSignUpMode && !usernameOrEmailInput.contains("@") && LuminaRepository.hasInvalidWhitespace(usernameOrEmailInput),
                    label = {
                        Text(if (isSignUpMode) "Email Address" else "Email or Username")
                    },
                    placeholder = {
                        Text(if (isSignUpMode) "you@example.com" else "Enter email or @username")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isSignUpMode) Icons.Filled.Email else Icons.Filled.Person,
                            contentDescription = if (isSignUpMode) "Email" else "Username"
                        )
                    },
                    trailingIcon = {
                        if (isSignUpMode && isEmailValidInSignUp) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Valid Email",
                                tint = LuminaEmerald
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isSignUpMode) KeyboardType.Email else KeyboardType.Ascii,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        focusedBorderColor = MaterialTheme.colorScheme.outline,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_primary_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = {
                        passwordInput = it
                        authError = null
                        forgotSuccessMessage = null
                    },
                    label = { Text("Password") },
                    placeholder = { Text("Minimum 6 characters") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Password"
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            modifier = Modifier.testTag("toggle_password_visibility")
                        ) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        focusedBorderColor = MaterialTheme.colorScheme.outline,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_password_input")
                )

                if (!isSignUpMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Forgot password?",
                            style = MaterialTheme.typography.labelMedium,
                            color = LuminaBlue,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showForgotDialog = true }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("forgot_password_button")
                        )
                    }
                }

                AnimatedVisibility(visible = authError != null) {
                    Text(
                        text = authError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                AnimatedVisibility(visible = forgotSuccessMessage != null) {
                    Text(
                        text = forgotSuccessMessage.orEmpty(),
                        color = LuminaEmerald,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = { handleCredentialsSubmit() },
                    enabled = !isLoading && usernameOrEmailInput.isNotBlank() && passwordInput.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LuminaCoral,
                        contentColor = Color.White,
                        disabledContainerColor = LuminaCoral.copy(alpha = 0.4f),
                        disabledContentColor = Color.White.copy(alpha = 0.8f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("primary_auth_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (isSignUpMode) "Next" else "Log In",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    )
                    Text(
                        text = "  OR  ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                OutlinedButton(
                    onClick = { handleDirectGoogleSignIn() },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("google_sign_in_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "G",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Continue with Google",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                    thickness = 0.5.dp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            isSignUpMode = !isSignUpMode
                            authError = null
                            forgotSuccessMessage = null
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("toggle_auth_mode_button")
                ) {
                    Text(
                        text = if (isSignUpMode) {
                            "Already have an account? "
                        } else {
                            "Don't have an account? "
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (isSignUpMode) "Log In" else "Sign Up",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LuminaCoral,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showForgotDialog) {
        var resetIdentifier by remember { mutableStateOf(usernameOrEmailInput) }
        var newResetPassword by remember { mutableStateOf("") }
        var resetError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text("Reset Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your email or username and choose a new password.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = resetIdentifier,
                        onValueChange = {
                            resetIdentifier = it
                            resetError = null
                        },
                        label = { Text("Username or Email") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newResetPassword,
                        onValueChange = {
                            newResetPassword = it
                            resetError = null
                        },
                        label = { Text("New Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (resetError != null) {
                        Text(
                            text = resetError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val key = if (resetIdentifier.contains("@")) {
                            resetIdentifier.trim().lowercase()
                        } else {
                            LuminaRepository.normalizeUsername(resetIdentifier)
                        }
                        if (key.length < 3) {
                            resetError = "Enter a valid username or email."
                        } else if (newResetPassword.length < 6) {
                            resetError = "New password must be at least 6 characters."
                        } else {
                            val newHash = LuminaRepository.hashPasswordOnly(newResetPassword)
                            prefs.edit().putString("cred_$key", newHash).commit()
                            scope.launch {
                                if (Firebase.auth.currentUser != null) {
                                    try {
                                        val dbId = context.getString(R.string.firestore_database_id)
                                        val repo = LuminaRepository(FirebaseFirestore.getInstance(dbId))
                                        repo.resetAccountPassword(key, newHash)
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                            usernameOrEmailInput = key
                            passwordInput = newResetPassword
                            showForgotDialog = false
                            authError = null
                            forgotSuccessMessage = "Password updated for $key. Tap Log In to continue."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LuminaCoral)
                ) {
                    Text("Update Password")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
