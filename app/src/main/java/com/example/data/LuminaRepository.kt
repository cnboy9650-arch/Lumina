package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

data class UploadedPostMedia(
    val downloadUrl: String,
    val storagePath: String
)

class LuminaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val storage: FirebaseStorage = Firebase.storage
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAuthUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    }

    /**
     * Purges any legacy demo/fake posts or fake conversations from older versions.
     */
    suspend fun purgeLegacyFakeSeedData() {
        try {
            val authUid = auth.currentUser?.uid ?: return
            val legacyPostsCol = db.collection("users").document(authUid).collection("posts")
            val legacyPosts = legacyPostsCol.get().await()
            for (doc in legacyPosts.documents) {
                doc.reference.delete().await()
            }
            val legacyConvsCol = db.collection("users").document(authUid).collection("conversations")
            val legacyConvs = legacyConvsCol.get().await()
            for (conv in legacyConvs.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                for (m in msgs.documents) {
                    m.reference.delete().await()
                }
                conv.reference.delete().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-fatal cleanup
        }
    }

    /**
     * Resolves, authenticates, or creates a real user profile without ever overwriting an existing account
     * or generating fake posts/followers.
     */
    suspend fun resolveAndAuthenticateAccount(
        identifier: String,
        passwordHash: String,
        authFlowMode: String,
        defaultDisplayName: String
    ): Result<UserProfile> {
        var path = "users"
        return try {
            val authUid = requireAuthUid()
            purgeLegacyFakeSeedData()

            val trimmedInput = identifier.trim()

            when (authFlowMode) {
                "SIGNUP_WITH_EMAIL" -> {
                    val email = trimmedInput.lowercase()
                    val accountId = accountIdFromEmail(email)
                    path = "users/$accountId"
                    val docRef = db.collection("users").document(accountId)
                    val existingSnap = docRef.get().await()

                    if (existingSnap.exists()) {
                        val existing = existingSnap.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        if (existing != null && existing.username.isNotBlank()) {
                            return Result.failure(
                                IllegalStateException("An account with email $email already exists. Please Log In instead.")
                            )
                        }
                    }

                    val payload = mapOf(
                        "userId" to accountId,
                        "authUid" to authUid,
                        "email" to email.take(120),
                        "displayName" to "",
                        "username" to "",
                        "bio" to "",
                        "avatarBase64" to "",
                        "passwordHash" to passwordHash.take(128),
                        "onboardingStep" to 1,
                        "privateAccount" to false,
                        "messagePrivacy" to "Everyone",
                        "activityStatusVisible" to true,
                        "profileVisibility" to "Public",
                        "notifyMessages" to true,
                        "notifyFollowers" to true,
                        "notifyLikes" to true,
                        "notifyComments" to true,
                        "notifyPush" to true,
                        "notifyEmail" to false,
                        "themeMode" to "SYSTEM",
                        "language" to "English",
                        "mediaQuality" to "HIGH",
                        "dataSaver" to false,
                        "autoplayPref" to "WIFI_ONLY",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                    val created = docRef.get().await().toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfile(
                        id = accountId,
                        userId = accountId,
                        authUid = authUid,
                        email = email,
                        passwordHash = passwordHash,
                        onboardingStep = 1
                    )
                    Result.success(created)
                }

                "LOGIN_EXISTING" -> {
                    // Resolve existing account by email OR by @username
                    val existingProfile: UserProfile? = if (trimmedInput.contains("@") && trimmedInput.substringAfter("@").contains(".")) {
                        val email = trimmedInput.lowercase()
                        val accountId = accountIdFromEmail(email)
                        path = "users/$accountId"
                        val snap = db.collection("users").document(accountId).get().await()
                        if (snap.exists()) {
                            snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } else {
                            val querySnap = db.collection("users")
                                .whereEqualTo("email", email)
                                .limit(1)
                                .get()
                                .await()
                            querySnap.documents.firstOrNull()?.toObject(
                                UserProfile::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                    } else {
                        val cleanUsername = normalizeUsername(trimmedInput)
                        path = "usernames/$cleanUsername"
                        val claimSnap = db.collection("usernames").document(cleanUsername).get().await()
                        val claimedUserId = claimSnap.getString("userId")
                        if (!claimedUserId.isNullOrBlank()) {
                            path = "users/$claimedUserId"
                            db.collection("users").document(claimedUserId).get().await()
                                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } else {
                            path = "users"
                            val querySnap = db.collection("users")
                                .whereEqualTo("username", cleanUsername)
                                .limit(1)
                                .get()
                                .await()
                            querySnap.documents.firstOrNull()?.toObject(
                                UserProfile::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                    }

                    if (existingProfile == null) {
                        return Result.failure(
                            IllegalStateException("Account not found for '$trimmedInput'. Please check your username/email or Sign Up first.")
                        )
                    }

                    if (existingProfile.passwordHash.isNotBlank() &&
                        passwordHash.isNotBlank() &&
                        existingProfile.passwordHash != passwordHash
                    ) {
                        return Result.failure(
                            IllegalStateException("Incorrect password for '$trimmedInput'. Please try again.")
                        )
                    }

                    // Clean up any legacy preset avatar strings if present from an older build
                    val cleanAvatar = if (existingProfile.avatarBase64.startsWith("PRESET_")) "" else existingProfile.avatarBase64
                    if (existingProfile.avatarBase64 != cleanAvatar ||
                        (existingProfile.passwordHash.isBlank() && passwordHash.isNotBlank())
                    ) {
                        val updates = mutableMapOf<String, Any>(
                            "avatarBase64" to cleanAvatar,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (existingProfile.passwordHash.isBlank() && passwordHash.isNotBlank()) {
                            updates["passwordHash"] = passwordHash
                        }
                        db.collection("users").document(existingProfile.userId).update(updates).await()
                    }

                    Result.success(existingProfile.copy(avatarBase64 = cleanAvatar))
                }

                else -> {
                    // GOOGLE_DIRECT_AUTO: Restore existing Google account or start Step 1 so user picks own username & password
                    val googleEmail = (auth.currentUser?.email ?: trimmedInput).trim().lowercase()
                    val accountId = if (googleEmail.contains("@")) accountIdFromEmail(googleEmail) else authUid
                    path = "users/$accountId"
                    val docRef = db.collection("users").document(accountId)
                    val snap = docRef.get().await()

                    if (snap.exists()) {
                        val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        if (existing != null) {
                            val cleanAvatar = if (existing.avatarBase64.startsWith("PRESET_")) "" else existing.avatarBase64
                            if (cleanAvatar != existing.avatarBase64) {
                                docRef.update(
                                    mapOf(
                                        "avatarBase64" to cleanAvatar,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                            return Result.success(existing.copy(avatarBase64 = cleanAvatar))
                        }
                    }

                    // Check if legacy document under authUid exists
                    val legacySnap = db.collection("users").document(authUid).get().await()
                    if (legacySnap.exists()) {
                        val legacy = legacySnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        if (legacy != null && legacy.username.isNotBlank()) {
                            val cleanAvatar = if (legacy.avatarBase64.startsWith("PRESET_")) "" else legacy.avatarBase64
                            return Result.success(legacy.copy(avatarBase64 = cleanAvatar))
                        }
                    }

                    val googleDisplayName = auth.currentUser?.displayName?.trim()?.take(80)
                        ?.ifBlank { defaultDisplayName.take(80) }
                        .orEmpty()

                    // Do NOT auto-create a username or skip password setup!
                    // Keep onboardingStep = 1 so the user chooses their own username (no spaces) and password.
                    val payload = mapOf(
                        "userId" to accountId,
                        "authUid" to authUid,
                        "email" to googleEmail.take(120),
                        "displayName" to googleDisplayName,
                        "username" to "",
                        "bio" to "",
                        "avatarBase64" to "",
                        "passwordHash" to "",
                        "onboardingStep" to 1,
                        "privateAccount" to false,
                        "messagePrivacy" to "Everyone",
                        "activityStatusVisible" to true,
                        "profileVisibility" to "Public",
                        "notifyMessages" to true,
                        "notifyFollowers" to true,
                        "notifyLikes" to true,
                        "notifyComments" to true,
                        "notifyPush" to true,
                        "notifyEmail" to false,
                        "themeMode" to "SYSTEM",
                        "language" to "English",
                        "mediaQuality" to "HIGH",
                        "dataSaver" to false,
                        "autoplayPref" to "WIFI_ONLY",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()

                    val created = docRef.get().await().toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfile(
                        id = accountId,
                        userId = accountId,
                        authUid = authUid,
                        email = googleEmail,
                        displayName = googleDisplayName,
                        username = "",
                        passwordHash = "",
                        onboardingStep = 1,
                        themeMode = "SYSTEM"
                    )
                    Result.success(created)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun resetAccountPassword(identifier: String, newPasswordHash: String): Result<String> {
        var path = "users"
        return try {
            requireAuthUid()
            val trimmed = identifier.trim()
            val targetProfile: UserProfile? = if (trimmed.contains("@")) {
                val email = trimmed.lowercase()
                val accountId = accountIdFromEmail(email)
                path = "users/$accountId"
                val snap = db.collection("users").document(accountId).get().await()
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                val cleanUser = normalizeUsername(trimmed)
                path = "usernames/$cleanUser"
                val claim = db.collection("usernames").document(cleanUser).get().await()
                val uid = claim.getString("userId")
                if (!uid.isNullOrBlank()) {
                    path = "users/$uid"
                    db.collection("users").document(uid).get().await()
                        .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }

            if (targetProfile == null) {
                return Result.failure(IllegalStateException("No registered account found for '$trimmed'."))
            }

            path = "users/${targetProfile.userId}"
            db.collection("users").document(targetProfile.userId).update(
                mapOf(
                    "passwordHash" to newPasswordHash.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(targetProfile.email.ifBlank { targetProfile.username })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(accountUserId: String): Flow<UserProfile?> = flow {
        requireAuthUid()
        val path = "users/$accountUserId"
        emitAll(
            db.collection("users").document(accountUserId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        val profile = snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        if (profile != null && profile.avatarBase64.startsWith("PRESET_")) {
                            profile.copy(avatarBase64 = "")
                        } else {
                            profile
                        }
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllRegisteredUsers(): Flow<List<UserProfile>> = flow {
        requireAuthUid()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.username.isNotBlank() }
                        .map { profile ->
                            if (profile.avatarBase64.startsWith("PRESET_")) {
                                profile.copy(avatarBase64 = "")
                            } else {
                                profile
                            }
                        }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Actively queries Firestore `/users` collection for accounts matching `rawQuery`
     * by `username` or `displayName`. Combines indexed Firestore range queries on both
     * `username` and `displayName` with a bounded case-insensitive substring fallback.
     */
    suspend fun searchUsersByUsernameOrDisplayName(rawQuery: String): Result<List<UserProfile>> {
        val path = "users"
        return try {
            requireAuthUid()
            val rawTrimmed = rawQuery.trim().removePrefix("@")
            val cleanedQuery = rawTrimmed.lowercase()

            val resultsById = linkedMapOf<String, UserProfile>()

            fun addProfile(profile: UserProfile) {
                if (profile.username.isBlank() && profile.displayName.isBlank()) return
                val sanitized = if (profile.avatarBase64.startsWith("PRESET_")) {
                    profile.copy(avatarBase64 = "")
                } else {
                    profile
                }
                resultsById[sanitized.userId] = sanitized
            }

            if (cleanedQuery.isNotBlank()) {
                // 1. Direct Firestore prefix query on normalized lowercase `username`
                val usernamePrefixSnap = db.collection("users")
                    .whereGreaterThanOrEqualTo("username", cleanedQuery)
                    .whereLessThanOrEqualTo("username", cleanedQuery + "\uf8ff")
                    .limit(30)
                    .get()
                    .await()
                usernamePrefixSnap
                    .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .forEach(::addProfile)

                // 2. Direct Firestore prefix query on `displayName` (raw & title-cased prefix)
                val displayPrefixes = linkedSetOf(rawTrimmed)
                val titleCased = rawTrimmed.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase() else it.toString()
                }
                displayPrefixes.add(titleCased)

                displayPrefixes.forEach { prefix ->
                    val displayNameSnap = db.collection("users")
                        .whereGreaterThanOrEqualTo("displayName", prefix)
                        .whereLessThanOrEqualTo("displayName", prefix + "\uf8ff")
                        .limit(30)
                        .get()
                        .await()
                    displayNameSnap
                        .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .forEach(::addProfile)
                }
            }

            // 3. Bounded collection query for case-insensitive substring matching on username & displayName
            val collectionSnap = db.collection("users")
                .limit(100)
                .get()
                .await()
            collectionSnap
                .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .forEach { profile ->
                    if (cleanedQuery.isBlank() ||
                        profile.username.lowercase().contains(cleanedQuery) ||
                        profile.displayName.lowercase().contains(cleanedQuery)
                    ) {
                        addProfile(profile)
                    }
                }

            val ranked = resultsById.values.sortedWith(
                compareByDescending<UserProfile> {
                    cleanedQuery.isNotBlank() && it.username.lowercase() == cleanedQuery
                }
                    .thenByDescending {
                        cleanedQuery.isNotBlank() && it.username.lowercase().startsWith(cleanedQuery)
                    }
                    .thenByDescending {
                        cleanedQuery.isNotBlank() && it.displayName.lowercase() == cleanedQuery
                    }
                    .thenByDescending {
                        cleanedQuery.isNotBlank() && it.displayName.lowercase().startsWith(cleanedQuery)
                    }
                    .thenBy { it.username.lowercase() }
            )
            Result.success(ranked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun checkUsernameAvailability(rawUsername: String, currentAccountUserId: String): Result<Boolean> {
        val normalized = normalizeUsername(rawUsername)
        if (!isValidUsernameFormat(normalized)) {
            return Result.success(false)
        }
        val path = "usernames/$normalized"
        return try {
            val snapshot = db.collection("usernames").document(normalized).get().await()
            if (!snapshot.exists()) {
                Result.success(true)
            } else {
                val ownerUid = snapshot.getString("userId") ?: ""
                Result.success(ownerUid == currentAccountUserId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun claimUsernameAndAdvance(
        accountUserId: String,
        rawUsername: String,
        email: String,
        displayName: String,
        avatarBase64: String,
        previousUsername: String,
        nextOnboardingStep: Int? = null,
        passwordHash: String? = null
    ): Result<String> {
        if (hasInvalidWhitespace(rawUsername)) {
            return Result.failure(IllegalArgumentException("Spaces are not allowed in username."))
        }
        val normalized = normalizeUsername(rawUsername)
        if (!isValidUsernameFormat(normalized)) {
            return Result.failure(
                IllegalArgumentException("Username must be 3-30 characters using letters, numbers, underscores, or hyphens (no spaces).")
            )
        }
        var path = "usernames/$normalized"
        return try {
            val authUid = requireAuthUid()
            val cleanAvatar = if (avatarBase64.startsWith("PRESET_")) "" else avatarBase64
            val claimRef = db.collection("usernames").document(normalized)
            val existingClaim = claimRef.get().await()
            if (existingClaim.exists()) {
                val ownerUid = existingClaim.getString("userId") ?: ""
                if (ownerUid != accountUserId) {
                    return Result.failure(IllegalStateException("Username @$normalized is already taken."))
                }
            }

            if (existingClaim.exists()) {
                claimRef.update(
                    mapOf(
                        "email" to email.take(120),
                        "displayName" to displayName.take(80),
                        "avatarBase64" to cleanAvatar,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                claimRef.set(
                    mapOf(
                        "userId" to accountUserId,
                        "authUid" to authUid,
                        "username" to normalized,
                        "email" to email.take(120),
                        "displayName" to displayName.take(80),
                        "avatarBase64" to cleanAvatar,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val prevNorm = normalizeUsername(previousUsername)
            if (prevNorm.isNotBlank() && prevNorm != normalized && isValidUsernameFormat(prevNorm)) {
                try {
                    val oldRef = db.collection("usernames").document(prevNorm)
                    val oldSnap = oldRef.get().await()
                    if (oldSnap.exists() && oldSnap.getString("userId") == accountUserId) {
                        oldRef.delete().await()
                    }
                } catch (_: Exception) {
                }
            }

            path = "users/$accountUserId"
            val userUpdates = mutableMapOf<String, Any>(
                "username" to normalized,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (nextOnboardingStep != null) {
                userUpdates["onboardingStep"] = nextOnboardingStep
            }
            if (!passwordHash.isNullOrBlank()) {
                userUpdates["passwordHash"] = passwordHash.take(128)
            }
            db.collection("users").document(accountUserId).update(userUpdates).await()
            Result.success(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(
        accountUserId: String,
        fields: Map<String, Any>
    ): Result<Unit> {
        val path = "users/$accountUserId"
        return try {
            requireAuthUid()
            val payload = fields.toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("users").document(accountUserId).update(payload).await()

            // Propagate updated displayName, username, or avatarBase64 to the user's authored posts
            val newUsername = payload["username"] as? String
            val newDisplayName = payload["displayName"] as? String
            val newAvatar = payload["avatarBase64"] as? String
            if (newUsername != null || newDisplayName != null || newAvatar != null) {
                try {
                    val authoredPosts = db.collection("posts")
                        .whereEqualTo("userId", accountUserId)
                        .get()
                        .await()
                    for (doc in authoredPosts.documents) {
                        val postUpdates = mutableMapOf<String, Any>(
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (newUsername != null) postUpdates["authorUsername"] = newUsername
                        if (newDisplayName != null) postUpdates["authorDisplayName"] = newDisplayName
                        if (newAvatar != null) postUpdates["authorAvatarBase64"] = newAvatar
                        doc.reference.update(postUpdates).await()
                    }
                } catch (_: Exception) {
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Streams all real public photo posts across the platform ordered by newest first.
     */
    fun observeAllFeedPosts(): Flow<List<Post>> = flow {
        requireAuthUid()
        val path = "posts"
        emitAll(
            db.collection("posts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter {
                            it.imageUrl.isNotBlank() ||
                                (!it.imageBase64.startsWith("SAMPLE_") && it.imageBase64.isNotBlank())
                        }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Explicitly fetches the latest public photo posts from Firestore (preferring fresh server data
     * with automatic fallback to local cache if temporarily offline) for pull-to-refresh.
     */
    suspend fun fetchLatestFeedPosts(): Result<List<Post>> {
        val path = "posts"
        return try {
            requireAuthUid()
            val query = db.collection("posts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
            val snapshot = try {
                query.get(Source.SERVER).await()
            } catch (serverError: FirebaseFirestoreException) {
                if (serverError.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                    query.get(Source.DEFAULT).await()
                } else {
                    throw serverError
                }
            }
            val posts = snapshot.toObjects(
                Post::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).filter {
                it.imageUrl.isNotBlank() ||
                    (!it.imageBase64.startsWith("SAMPLE_") && it.imageBase64.isNotBlank())
            }
            Result.success(posts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    /**
     * Streams a specific user's own posts directly from Firestore (/posts where userId == accountUserId),
     * sorted newest first.
     */
    fun observeUserPosts(accountUserId: String): Flow<List<Post>> = flow {
        requireAuthUid()
        val path = "posts"
        emitAll(
            db.collection("posts")
                .whereEqualTo("userId", accountUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter {
                            it.imageUrl.isNotBlank() ||
                                (!it.imageBase64.startsWith("SAMPLE_") && it.imageBase64.isNotBlank())
                        }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun generatePostId(): String = db.collection("posts").document().id

    /**
     * Uploads a post's cropped JPEG bytes to Firebase Storage at posts/{authUid}/{postId}.jpg
     * and returns the HTTPS download URL and storage path.
     */
    suspend fun uploadPostImageToStorage(
        postId: String,
        jpegBytes: ByteArray,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadedPostMedia> {
        return try {
            val authUid = requireAuthUid()
            require(postId.isNotBlank()) { "Post ID is required for Storage upload." }
            require(jpegBytes.isNotEmpty()) { "Selected image is empty. Please pick a photo from your gallery." }

            val storagePath = "posts/$authUid/$postId.jpg"
            val storageRef = storage.reference.child(storagePath)
            val metadata = StorageMetadata.Builder()
                .setContentType("image/jpeg")
                .setCustomMetadata("postId", postId)
                .setCustomMetadata("authUid", authUid)
                .build()

            val uploadTask = storageRef.putBytes(jpegBytes, metadata)
            uploadTask.addOnProgressListener { snapshot ->
                val total = snapshot.totalByteCount
                if (total > 0L) {
                    val fraction = (snapshot.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    onProgress(fraction)
                }
            }

            uploadTask.await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            require(downloadUrl.startsWith("https://")) {
                "Firebase Storage did not return a valid HTTPS download URL."
            }
            onProgress(1f)
            Result.success(
                UploadedPostMedia(
                    downloadUrl = downloadUrl,
                    storagePath = storagePath
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createPost(
        accountUserId: String,
        authorUsername: String,
        authorDisplayName: String,
        authorAvatarBase64: String,
        imageUrl: String = "",
        imageStoragePath: String = "",
        imageBase64: String = "",
        caption: String,
        hashtags: String,
        locationTag: String,
        taggedUsernames: String,
        aspectRatioLabel: String,
        commentsEnabled: Boolean,
        postId: String? = null
    ): Result<String> {
        var path = "posts"
        return try {
            val authUid = requireAuthUid()
            val cleanUrl = imageUrl.trim().take(2048)
            val cleanStoragePath = imageStoragePath.trim().take(300)
            require(cleanUrl.startsWith("https://") || (imageBase64.isNotBlank() && !imageBase64.startsWith("SAMPLE_"))) {
                "Please select and crop a real photo from your device gallery or camera."
            }
            val docRef = if (!postId.isNullOrBlank()) {
                db.collection("posts").document(postId)
            } else {
                db.collection("posts").document()
            }
            path = docRef.path
            val cleanAvatar = if (authorAvatarBase64.startsWith("PRESET_")) "" else authorAvatarBase64
            val normalizedTags = normalizeHashtags(hashtags)
            val payload = mapOf(
                "userId" to accountUserId,
                "authUid" to authUid,
                "authorUsername" to authorUsername.take(40),
                "authorDisplayName" to authorDisplayName.take(80),
                "authorAvatarBase64" to cleanAvatar,
                "imageUrl" to cleanUrl,
                "imageStoragePath" to cleanStoragePath,
                "imageBase64" to imageBase64,
                "caption" to caption.trim().take(1000),
                "hashtags" to normalizedTags.take(300),
                "locationTag" to locationTag.trim().take(120),
                "taggedUsernames" to taggedUsernames.trim().take(300),
                "aspectRatioLabel" to aspectRatioLabel.take(20),
                "commentsEnabled" to commentsEnabled,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Streams all real-time collaboration & mention requests so invited users receive live requests
     * and feed cards/profiles automatically display accepted collaborations.
     */
    fun observeCollaborationRequests(): Flow<List<CollaborationRequest>> = flow {
        requireAuthUid()
        val path = "collaboration_requests"
        emitAll(
            db.collection("collaboration_requests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CollaborationRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendCollaborationRequest(
        postId: String,
        postImageBase64: String,
        postCaption: String,
        fromProfile: UserProfile,
        toProfile: UserProfile,
        requestType: String = "COLLABORATION"
    ): Result<Unit> {
        if (postId.isBlank() || fromProfile.userId == toProfile.userId) return Result.success(Unit)
        val safeType = if (requestType == "MENTION") "MENTION" else "COLLABORATION"
        val requestId = "${postId}_${toProfile.userId}"
        val path = "collaboration_requests/$requestId"
        return try {
            val authUid = requireAuthUid()
            val cleanAvatar = if (fromProfile.avatarBase64.startsWith("PRESET_")) "" else fromProfile.avatarBase64
            db.collection("collaboration_requests").document(requestId).set(
                mapOf(
                    "postId" to postId.take(128),
                    "postImageBase64" to postImageBase64,
                    "postCaption" to postCaption.trim().take(300),
                    "fromUserId" to fromProfile.userId.take(128),
                    "fromUsername" to fromProfile.username.take(40),
                    "fromDisplayName" to fromProfile.displayName.take(80),
                    "fromAvatarBase64" to cleanAvatar,
                    "toUserId" to toProfile.userId.take(128),
                    "toUsername" to toProfile.username.take(40),
                    "toDisplayName" to toProfile.displayName.take(80),
                    "requestType" to safeType,
                    "status" to "PENDING",
                    "authUid" to authUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToCollaborationRequest(
        requestId: String,
        accept: Boolean
    ): Result<Unit> {
        val path = "collaboration_requests/$requestId"
        return try {
            val authUid = requireAuthUid()
            val newStatus = if (accept) "ACCEPTED" else "DECLINED"
            db.collection("collaboration_requests").document(requestId).update(
                mapOf(
                    "status" to newStatus,
                    "authUid" to authUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireAuthUid()
            require(postId.isNotBlank()) { "Post ID missing" }
            val postRef = db.collection("posts").document(postId)
            val existingPost = try {
                postRef.get().await().toObject(Post::class.java)
            } catch (_: Exception) {
                null
            }
            postRef.delete().await()

            // Best-effort cleanup of the uploaded Firebase Storage object
            val storagePath = existingPost?.imageStoragePath.orEmpty()
            if (storagePath.isNotBlank()) {
                try {
                    storage.reference.child(storagePath).delete().await()
                } catch (_: Exception) {
                }
            }

            // Clean up likes & comments (both sub-collection and legacy) for this post
            try {
                val likes = db.collection("post_likes").whereEqualTo("postId", postId).get().await()
                for (doc in likes.documents) doc.reference.delete().await()
                val subComments = db.collection("posts").document(postId).collection("comments").get().await()
                for (doc in subComments.documents) doc.reference.delete().await()
                val comments = db.collection("post_comments").whereEqualTo("postId", postId).get().await()
                for (doc in comments.documents) doc.reference.delete().await()
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Real Likes System (/post_likes/{postId}_{userId})
     */
    fun observeAllPostLikes(): Flow<List<PostLike>> = flow {
        requireAuthUid()
        val path = "post_likes"
        emitAll(
            db.collection("post_likes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PostLike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun togglePostLike(
        postId: String,
        accountUserId: String,
        targetLiked: Boolean? = null
    ): Result<Boolean> {
        val likeId = "${postId}_$accountUserId"
        val path = "post_likes/$likeId"
        return try {
            val authUid = requireAuthUid()
            require(postId.isNotBlank()) { "Post ID missing." }
            require(accountUserId.isNotBlank()) { "User ID missing." }
            val docRef = db.collection("post_likes").document(likeId)
            val shouldLike = targetLiked ?: !docRef.get().await().exists()
            if (!shouldLike) {
                docRef.delete().await()
                Result.success(false)
            } else {
                docRef.set(
                    mapOf(
                        "postId" to postId,
                        "userId" to accountUserId,
                        "authUid" to authUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Private Saved / Bookmarked Posts System (/saved_posts/{postId}_{userId})
     * Scoped strictly to the authenticated owner (authUid == request.auth.uid and userId == accountUserId).
     */
    fun observeUserSavedPosts(accountUserId: String): Flow<List<SavedPost>> = flow {
        val authUid = requireAuthUid()
        val path = "saved_posts"
        emitAll(
            db.collection("saved_posts")
                .whereEqualTo("authUid", authUid)
                .whereEqualTo("userId", accountUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavedPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun toggleSavedPost(postId: String, accountUserId: String): Result<Boolean> {
        val saveId = "${postId}_$accountUserId"
        val path = "saved_posts/$saveId"
        return try {
            val authUid = requireAuthUid()
            require(postId.isNotBlank()) { "Post ID missing" }
            require(accountUserId.isNotBlank()) { "User ID missing" }
            val docRef = db.collection("saved_posts").document(saveId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.delete().await()
                Result.success(false)
            } else {
                docRef.set(
                    mapOf(
                        "postId" to postId,
                        "userId" to accountUserId,
                        "authUid" to authUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Content Reporting System (/reports/{postId}_{reporterUserId})
     * Allows authenticated users to flag inappropriate posts, storing details in /reports.
     */
    fun observeUserReports(accountUserId: String): Flow<List<PostReport>> = flow {
        val authUid = requireAuthUid()
        val path = "reports"
        emitAll(
            db.collection("reports")
                .whereEqualTo("authUid", authUid)
                .whereEqualTo("reporterUserId", accountUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PostReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitPostReport(
        post: Post,
        reporterProfile: UserProfile,
        reason: String,
        details: String
    ): Result<Unit> {
        val reportId = "${post.id}_${reporterProfile.userId}"
        val path = "reports/$reportId"
        return try {
            val authUid = requireAuthUid()
            require(post.id.isNotBlank()) { "Post ID missing" }
            require(reporterProfile.userId.isNotBlank()) { "Reporter user ID missing" }
            val cleanReason = reason.trim().take(120)
            require(cleanReason.isNotBlank()) { "Please select a reason for reporting this post." }
            val cleanDetails = details.trim().take(1000)

            val docRef = db.collection("reports").document(reportId)
            val payload = mapOf(
                "postId" to post.id.take(128),
                "postAuthorId" to post.userId.take(128),
                "postAuthorUsername" to post.authorUsername.take(40),
                "reporterUserId" to reporterProfile.userId.take(128),
                "reporterUsername" to reporterProfile.username.take(40),
                "authUid" to authUid,
                "reason" to cleanReason,
                "details" to cleanDetails,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Real Comments System using Firestore Sub-collection (/posts/{postId}/comments/{commentId})
     * Also merges any legacy /post_comments records when aggregating feed comment counts.
     */
    fun observePostComments(postId: String): Flow<List<PostComment>> = flow {
        requireAuthUid()
        require(postId.isNotBlank()) { "Post ID is required to observe comments." }
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts")
                .document(postId)
                .collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllPostComments(): Flow<List<PostComment>> = flow {
        requireAuthUid()
        val subCollectionFlow = db.collectionGroup("comments")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PostComment::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser != null) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, "posts/*/comments")
                }
                emit(emptyList())
            }

        val legacyCommentsFlow = db.collection("post_comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PostComment::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser != null) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, "post_comments")
                }
                emit(emptyList())
            }

        emitAll(
            combine(subCollectionFlow, legacyCommentsFlow) { subComments, legacyComments ->
                val merged = LinkedHashMap<String, PostComment>()
                legacyComments.forEach { if (it.id.isNotBlank()) merged[it.id] = it }
                subComments.forEach { if (it.id.isNotBlank()) merged[it.id] = it }
                merged.values.sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
        )
    }

    suspend fun addPostComment(
        post: Post,
        commenterProfile: UserProfile,
        text: String
    ): Result<Unit> {
        var path = "posts/${post.id}/comments"
        return try {
            val authUid = requireAuthUid()
            require(post.id.isNotBlank()) { "Post ID missing." }
            require(post.commentsEnabled) { "Comments are disabled for this post." }
            val trimmed = text.trim()
            require(trimmed.isNotBlank()) { "Comment cannot be empty." }

            val docRef = db.collection("posts")
                .document(post.id)
                .collection("comments")
                .document()
            path = docRef.path
            val cleanAvatar = if (commenterProfile.avatarBase64.startsWith("PRESET_")) "" else commenterProfile.avatarBase64
            docRef.set(
                mapOf(
                    "postId" to post.id,
                    "userId" to commenterProfile.userId,
                    "authUid" to authUid,
                    "authorUsername" to commenterProfile.username.take(40),
                    "authorDisplayName" to commenterProfile.displayName.take(80),
                    "authorAvatarBase64" to cleanAvatar,
                    "text" to trimmed.take(1000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePostComment(postId: String, commentId: String): Result<Unit> {
        val path = if (postId.isNotBlank()) "posts/$postId/comments/$commentId" else "post_comments/$commentId"
        return try {
            requireAuthUid()
            require(commentId.isNotBlank()) { "Comment ID missing." }
            if (postId.isNotBlank()) {
                val subRef = db.collection("posts")
                    .document(postId)
                    .collection("comments")
                    .document(commentId)
                val subSnap = subRef.get().await()
                if (subSnap.exists()) {
                    subRef.delete().await()
                    return Result.success(Unit)
                }
            }
            db.collection("post_comments").document(commentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Real Follow & Unfollow System:
     * - Per-user sub-collection: /users/{userId}/following/{targetUserId}
     * - Global follow index (for follower counts): /follows/{followerId}_{followingId}
     */
    fun observeAllFollows(): Flow<List<FollowRelation>> = flow {
        requireAuthUid()
        val path = "follows"
        emitAll(
            db.collection("follows")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FollowRelation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Streams the signed-in user's /users/{accountUserId}/following sub-collection in real time.
     */
    fun observeUserFollowing(accountUserId: String): Flow<List<FollowingEntry>> = flow {
        requireAuthUid()
        require(accountUserId.isNotBlank()) { "Account user ID is required to observe following." }
        val path = "users/$accountUserId/following"
        emitAll(
            db.collection("users")
                .document(accountUserId)
                .collection("following")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FollowingEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun toggleFollowUser(
        followerUserId: String,
        targetUserId: String,
        targetProfile: UserProfile? = null,
        targetFollowing: Boolean? = null
    ): Result<Boolean> {
        require(followerUserId.isNotBlank() && targetUserId.isNotBlank()) {
            "User IDs must be non-blank."
        }
        require(followerUserId != targetUserId) { "You cannot follow your own account." }
        val followId = "${followerUserId}_$targetUserId"
        val subCollectionPath = "users/$followerUserId/following/$targetUserId"
        return try {
            val authUid = requireAuthUid()
            val followingSubDocRef = db.collection("users")
                .document(followerUserId)
                .collection("following")
                .document(targetUserId)
            val globalFollowDocRef = db.collection("follows").document(followId)

            val shouldFollow = targetFollowing ?: run {
                val subSnap = followingSubDocRef.get().await()
                val globalSnap = if (subSnap.exists()) null else globalFollowDocRef.get().await()
                !(subSnap.exists() || (globalSnap?.exists() == true))
            }

            val batch = db.batch()
            if (shouldFollow) {
                val cleanAvatar = if (targetProfile?.avatarBase64?.startsWith("PRESET_") == true) {
                    ""
                } else {
                    targetProfile?.avatarBase64.orEmpty()
                }
                batch.set(
                    followingSubDocRef,
                    mapOf(
                        "followerId" to followerUserId,
                        "followingId" to targetUserId,
                        "authUid" to authUid,
                        "targetUsername" to targetProfile?.username.orEmpty().take(40),
                        "targetDisplayName" to targetProfile?.displayName.orEmpty().take(80),
                        "targetAvatarBase64" to cleanAvatar,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    globalFollowDocRef,
                    mapOf(
                        "followerId" to followerUserId,
                        "followingId" to targetUserId,
                        "authUid" to authUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.delete(followingSubDocRef)
                batch.delete(globalFollowDocRef)
            }
            batch.commit().await()
            Result.success(shouldFollow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, subCollectionPath)
            Result.failure(e)
        }
    }

    /**
     * Real User-to-User Direct Conversations (/conversations/{conversationId})
     */
    fun observeConversations(accountUserId: String): Flow<List<Conversation>> = flow {
        requireAuthUid()
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.userAId == accountUserId || it.userBId == accountUserId }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = flow {
        requireAuthUid()
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getOrCreateDirectConversation(
        currentUser: UserProfile,
        peerUser: UserProfile
    ): Result<String> {
        require(currentUser.userId != peerUser.userId) { "Cannot message yourself." }
        val sorted = listOf(currentUser, peerUser).sortedBy { it.userId }
        val userA = sorted[0]
        val userB = sorted[1]
        val convId = "conv_${userA.userId.take(24)}_${userB.userId.take(24)}"
        val path = "conversations/$convId"
        return try {
            val authUid = requireAuthUid()
            val docRef = db.collection("conversations").document(convId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userAId" to userA.userId,
                        "userAUsername" to userA.username.take(40),
                        "userADisplayName" to userA.displayName.take(80),
                        "userAAvatarBase64" to if (userA.avatarBase64.startsWith("PRESET_")) "" else userA.avatarBase64,
                        "userATyping" to false,
                        "userAUnreadCount" to 0,
                        "userBId" to userB.userId,
                        "userBUsername" to userB.username.take(40),
                        "userBDisplayName" to userB.displayName.take(80),
                        "userBAvatarBase64" to if (userB.avatarBase64.startsWith("PRESET_")) "" else userB.avatarBase64,
                        "userBTyping" to false,
                        "userBUnreadCount" to 0,
                        "lastMessageText" to "",
                        "lastSenderId" to currentUser.userId,
                        "lastMessageRead" to false,
                        "authUid" to authUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTypingStatus(
        conversationId: String,
        typingField: String,
        isTyping: Boolean
    ): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            val authUid = requireAuthUid()
            require(conversationId.isNotBlank()) { "Conversation ID missing" }
            require(typingField == "userATyping" || typingField == "userBTyping") {
                "Invalid typing status field"
            }
            db.collection("conversations")
                .document(conversationId)
                .update(
                    mapOf(
                        typingField to isTyping,
                        "authUid" to authUid
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        senderUserId: String,
        text: String,
        imageBase64: String = "",
        typingFieldToReset: String? = null,
        recipientUnreadField: String? = null
    ): Result<String> {
        var path = "conversations/$conversationId/messages"
        return try {
            val authUid = requireAuthUid()
            require(conversationId.isNotBlank()) { "Conversation ID missing" }
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            msgRef.set(
                mapOf(
                    "conversationId" to conversationId,
                    "senderId" to senderUserId.take(128),
                    "authUid" to authUid,
                    "text" to text.trim().take(2000),
                    "imageBase64" to imageBase64,
                    "readByRecipient" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val preview = when {
                text.isNotBlank() -> text.trim().take(500)
                imageBase64.isNotBlank() -> "Sent a photo"
                else -> ""
            }
            val convUpdates = mutableMapOf<String, Any>(
                "lastMessageText" to preview,
                "lastSenderId" to senderUserId.take(128),
                "lastMessageRead" to false,
                "authUid" to authUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (typingFieldToReset == "userATyping" || typingFieldToReset == "userBTyping") {
                convUpdates[typingFieldToReset] = false
            }
            if (recipientUnreadField == "userAUnreadCount" || recipientUnreadField == "userBUnreadCount") {
                convUpdates[recipientUnreadField] = FieldValue.increment(1)
            }
            convRef.update(convUpdates).await()

            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markConversationMessagesRead(
        conversation: Conversation,
        currentUserId: String,
        unreadMessageIds: List<String>
    ): Result<Unit> {
        val convId = conversation.id
        val path = "conversations/$convId/messages"
        return try {
            val authUid = requireAuthUid()
            require(convId.isNotBlank()) { "Conversation ID missing" }
            val convRef = db.collection("conversations").document(convId)
            val batch = db.batch()
            var hasWrites = false

            unreadMessageIds.take(400).forEach { msgId ->
                if (msgId.isNotBlank()) {
                    val msgRef = convRef.collection("messages").document(msgId)
                    batch.update(
                        msgRef,
                        mapOf(
                            "readByRecipient" to true,
                            "readAt" to FieldValue.serverTimestamp()
                        )
                    )
                    hasWrites = true
                }
            }

            val needsConvUpdate = conversation.unreadCountFor(currentUserId) > 0 ||
                (conversation.lastSenderId.isNotBlank() &&
                    conversation.lastSenderId != currentUserId &&
                    !conversation.lastMessageRead)

            if (needsConvUpdate) {
                val convUpdates = mutableMapOf<String, Any>(
                    conversation.myUnreadFieldFor(currentUserId) to 0,
                    "authUid" to authUid
                )
                if (conversation.lastSenderId.isNotBlank() && conversation.lastSenderId != currentUserId) {
                    convUpdates["lastMessageRead"] = true
                }
                batch.update(convRef, convUpdates)
                hasWrites = true
            }

            if (hasWrites) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(
        conversationId: String,
        messageId: String
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireAuthUid()
            require(conversationId.isNotBlank() && messageId.isNotBlank()) {
                "Invalid message reference"
            }
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            requireAuthUid()
            require(conversationId.isNotBlank()) { "Conversation ID missing" }
            val convRef = db.collection("conversations").document(conversationId)
            try {
                val msgs = convRef.collection("messages").get().await()
                for (doc in msgs.documents) {
                    try {
                        doc.reference.delete().await()
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(accountUserId: String, currentUsername: String): Result<Unit> {
        val path = "users/$accountUserId"
        return try {
            requireAuthUid()
            val normUser = normalizeUsername(currentUsername)
            if (normUser.isNotBlank() && isValidUsernameFormat(normUser)) {
                try {
                    val claimRef = db.collection("usernames").document(normUser)
                    val claimSnap = claimRef.get().await()
                    if (claimSnap.exists() && claimSnap.getString("userId") == accountUserId) {
                        claimRef.delete().await()
                    }
                } catch (_: Exception) {
                }
            }
            val posts = db.collection("posts").whereEqualTo("userId", accountUserId).get().await()
            for (doc in posts.documents) {
                doc.reference.delete().await()
            }
            db.collection("users").document(accountUserId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Firebase Cloud Messaging (FCM) Device Token & Notification Event System
     * - Stores private per-user FCM tokens at /fcm_tokens/{accountUserId}
     * - Emits structured notification events at /notifications/{notificationId}
     */
    suspend fun saveFcmDeviceToken(
        accountUserId: String,
        fcmToken: String
    ): Result<Unit> {
        val cleanUserId = accountUserId.trim().take(128)
        val cleanToken = fcmToken.trim().take(512)
        if (cleanUserId.isBlank() || cleanToken.isBlank()) {
            return Result.failure(IllegalArgumentException("User ID or FCM token is blank."))
        }
        val path = "fcm_tokens/$cleanUserId"
        return try {
            val authUid = requireAuthUid()
            val docRef = db.collection("fcm_tokens").document(cleanUserId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "fcmToken" to cleanToken,
                        "platform" to "ANDROID",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to cleanUserId,
                        "authUid" to authUid,
                        "fcmToken" to cleanToken,
                        "platform" to "ANDROID",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createNotificationEvent(
        recipientUserId: String,
        senderUserId: String,
        senderUsername: String,
        senderDisplayName: String,
        type: String,
        title: String,
        body: String,
        targetId: String = ""
    ): Result<String> {
        val cleanRecipient = recipientUserId.trim().take(128)
        val cleanSender = senderUserId.trim().take(128)
        if (cleanRecipient.isBlank() || cleanSender.isBlank() || cleanRecipient == cleanSender) {
            return Result.success("")
        }
        var path = "notifications"
        return try {
            val authUid = requireAuthUid()
            val docRef = db.collection("notifications").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "recipientUserId" to cleanRecipient,
                    "senderUserId" to cleanSender,
                    "senderUsername" to senderUsername.trim().take(40),
                    "senderDisplayName" to senderDisplayName.trim().take(80),
                    "type" to type,
                    "title" to title.trim().ifBlank { "Lumina" }.take(160),
                    "body" to body.trim().ifBlank { "You have a new update." }.take(500),
                    "targetId" to targetId.trim().take(128),
                    "read" to false,
                    "delivered" to false,
                    "authUid" to authUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeIncomingNotifications(accountUserId: String): Flow<List<PushNotificationEvent>> = flow {
        requireAuthUid()
        val path = "notifications"
        emitAll(
            db.collection("notifications")
                .whereEqualTo("recipientUserId", accountUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PushNotificationEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun markNotificationDelivered(
        notificationId: String,
        markRead: Boolean = false
    ): Result<Unit> {
        if (notificationId.isBlank()) return Result.success(Unit)
        val path = "notifications/$notificationId"
        return try {
            val authUid = requireAuthUid()
            val updates = mutableMapOf<String, Any>(
                "delivered" to true,
                "authUid" to authUid
            )
            if (markRead) {
                updates["read"] = true
            }
            db.collection("notifications").document(notificationId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notificationIds: List<String>): Result<Unit> {
        val cleanIds = notificationIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(Unit)
        val path = "notifications"
        return try {
            val authUid = requireAuthUid()
            cleanIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { notifId ->
                    val ref = db.collection("notifications").document(notifId)
                    batch.update(
                        ref,
                        mapOf(
                            "delivered" to true,
                            "read" to true,
                            "authUid" to authUid
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Story Highlights sub-collection (/users/{userId}/highlights/{highlightId})
     * Showcases curated collections of past posts on user profiles.
     */
    fun observeUserHighlights(accountUserId: String): Flow<List<StoryHighlight>> = flow {
        requireAuthUid()
        require(accountUserId.isNotBlank()) { "Account user ID is required to observe highlights." }
        val path = "users/$accountUserId/highlights"
        emitAll(
            db.collection("users")
                .document(accountUserId)
                .collection("highlights")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StoryHighlight::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createStoryHighlight(
        accountUserId: String,
        title: String,
        postIds: List<String>,
        coverImageUrl: String,
        coverImageBase64: String
    ): Result<String> {
        var path = "users/$accountUserId/highlights"
        return try {
            val authUid = requireAuthUid()
            require(accountUserId.isNotBlank()) { "Account user ID is missing." }
            val cleanTitle = title.trim().take(32)
            require(cleanTitle.isNotBlank()) { "Highlight title is required." }
            val cleanPostIds = postIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(30)
            require(cleanPostIds.isNotEmpty()) { "Select at least one post." }

            val safeCoverUrl = if (coverImageUrl.startsWith("https://")) coverImageUrl.take(2048) else ""
            val safeCoverBase64 = if (safeCoverUrl.isNotBlank()) "" else coverImageBase64.take(800000)

            val docRef = db.collection("users")
                .document(accountUserId)
                .collection("highlights")
                .document()
            path = docRef.path

            val payload = mapOf(
                "userId" to accountUserId,
                "authUid" to authUid,
                "title" to cleanTitle,
                "coverImageUrl" to safeCoverUrl,
                "coverImageBase64" to safeCoverBase64,
                "postIds" to cleanPostIds,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStoryHighlight(
        accountUserId: String,
        highlightId: String,
        title: String,
        postIds: List<String>,
        coverImageUrl: String,
        coverImageBase64: String
    ): Result<Unit> {
        val path = "users/$accountUserId/highlights/$highlightId"
        return try {
            requireAuthUid()
            require(accountUserId.isNotBlank() && highlightId.isNotBlank()) { "Highlight reference is missing." }
            val cleanTitle = title.trim().take(32)
            require(cleanTitle.isNotBlank()) { "Highlight title is required." }
            val cleanPostIds = postIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(30)
            require(cleanPostIds.isNotEmpty()) { "Select at least one post." }

            val safeCoverUrl = if (coverImageUrl.startsWith("https://")) coverImageUrl.take(2048) else ""
            val safeCoverBase64 = if (safeCoverUrl.isNotBlank()) "" else coverImageBase64.take(800000)

            db.collection("users")
                .document(accountUserId)
                .collection("highlights")
                .document(highlightId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "coverImageUrl" to safeCoverUrl,
                        "coverImageBase64" to safeCoverBase64,
                        "postIds" to cleanPostIds,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStoryHighlight(
        accountUserId: String,
        highlightId: String
    ): Result<Unit> {
        val path = "users/$accountUserId/highlights/$highlightId"
        return try {
            requireAuthUid()
            require(accountUserId.isNotBlank() && highlightId.isNotBlank()) { "Highlight reference is missing." }
            db.collection("users")
                .document(accountUserId)
                .collection("highlights")
                .document(highlightId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * 24-Hour Stories System (/stories/{storyId} & /stories/{storyId}/views/{viewerId})
     */
    fun generateStoryId(): String = db.collection("stories").document().id

    fun observeActiveStories(): Flow<List<Story>> = flow {
        requireAuthUid()
        val path = "stories"
        emitAll(
            db.collection("stories")
                .snapshots()
                .map { snapshot ->
                    val nowMs = System.currentTimeMillis()
                    snapshot.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { story ->
                            val hasMedia = story.imageUrl.isNotBlank() || story.imageBase64.isNotBlank()
                            val expMs = story.expiresAt?.toDate()?.time
                            val notExpired = expMs == null || expMs > nowMs
                            hasMedia && notExpired
                        }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun uploadStoryImageToStorage(
        storyId: String,
        jpegBytes: ByteArray
    ): Result<UploadedPostMedia> {
        return try {
            val authUid = requireAuthUid()
            require(storyId.isNotBlank() && jpegBytes.isNotEmpty()) { "Story image is empty." }
            val storagePath = "stories/$authUid/$storyId.jpg"
            val storageRef = storage.reference.child(storagePath)
            val metadata = StorageMetadata.Builder()
                .setContentType("image/jpeg")
                .setCustomMetadata("storyId", storyId)
                .setCustomMetadata("authUid", authUid)
                .build()
            storageRef.putBytes(jpegBytes, metadata).await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            require(downloadUrl.startsWith("https://")) { "Invalid Storage download URL." }
            Result.success(UploadedPostMedia(downloadUrl = downloadUrl, storagePath = storagePath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createStory(
        accountUserId: String,
        authorUsername: String,
        authorDisplayName: String,
        authorAvatarBase64: String,
        imageUrl: String = "",
        imageStoragePath: String = "",
        imageBase64: String = "",
        caption: String = "",
        locationTag: String = "",
        storyId: String? = null
    ): Result<String> {
        var path = "stories"
        return try {
            val authUid = requireAuthUid()
            val cleanUrl = if (imageUrl.startsWith("https://")) imageUrl.take(2048) else ""
            val cleanStoragePath = imageStoragePath.trim().take(300)
            val cleanBase64 = if (cleanUrl.isNotBlank()) "" else imageBase64.take(800000)
            require(cleanUrl.isNotBlank() || cleanBase64.isNotBlank()) { "Please select a photo for your story." }

            val docRef = if (!storyId.isNullOrBlank()) {
                db.collection("stories").document(storyId)
            } else {
                db.collection("stories").document()
            }
            path = docRef.path
            val cleanAvatar = if (authorAvatarBase64.startsWith("PRESET_")) "" else authorAvatarBase64
            val expiresAt = com.google.firebase.Timestamp(
                java.util.Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L)
            )
            val payload = mapOf(
                "userId" to accountUserId,
                "authUid" to authUid,
                "authorUsername" to authorUsername.take(40),
                "authorDisplayName" to authorDisplayName.take(80),
                "authorAvatarBase64" to cleanAvatar,
                "imageUrl" to cleanUrl,
                "imageStoragePath" to cleanStoragePath,
                "imageBase64" to cleanBase64,
                "caption" to caption.trim().take(300),
                "locationTag" to locationTag.trim().take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAt
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireAuthUid()
            require(storyId.isNotBlank()) { "Story ID missing." }
            val storyRef = db.collection("stories").document(storyId)
            val existing = try {
                storyRef.get().await().toObject(Story::class.java)
            } catch (_: Exception) {
                null
            }
            storyRef.delete().await()
            val storagePath = existing?.imageStoragePath.orEmpty()
            if (storagePath.isNotBlank()) {
                try {
                    storage.reference.child(storagePath).delete().await()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordStoryView(storyId: String, viewerProfile: UserProfile): Result<Unit> {
        val viewerId = viewerProfile.userId
        val path = "stories/$storyId/views/$viewerId"
        return try {
            val authUid = requireAuthUid()
            if (storyId.isBlank() || viewerId.isBlank()) return Result.success(Unit)
            val cleanAvatar = if (viewerProfile.avatarBase64.startsWith("PRESET_")) "" else viewerProfile.avatarBase64
            db.collection("stories")
                .document(storyId)
                .collection("views")
                .document(viewerId)
                .set(
                    mapOf(
                        "storyId" to storyId,
                        "viewerUserId" to viewerId,
                        "viewerUsername" to viewerProfile.username.take(40),
                        "viewerDisplayName" to viewerProfile.displayName.take(80),
                        "viewerAvatarBase64" to cleanAvatar,
                        "authUid" to authUid,
                        "viewedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeStoryViews(storyId: String): Flow<List<StoryView>> = flow {
        requireAuthUid()
        if (storyId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "stories/$storyId/views"
        emitAll(
            db.collection("stories")
                .document(storyId)
                .collection("views")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StoryView::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.viewedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    companion object {
        fun hasInvalidWhitespace(input: String): Boolean {
            return input.any { it.isWhitespace() }
        }

        fun normalizeUsername(input: String): String {
            return input
                .removePrefix("@")
                .lowercase()
                .replace(".", "_")
        }

        fun isValidUsernameFormat(username: String): Boolean {
            if (username.any { it.isWhitespace() }) return false
            if (username.length !in 3..30) return false
            return username.matches(Regex("^[a-zA-Z0-9_\\-]+$"))
        }

        fun normalizeHashtags(raw: String): String {
            val tokens = raw.split(Regex("[\\s,]+"))
                .map { it.trim().trimStart('#').replace(Regex("[^a-zA-Z0-9_]"), "") }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
            return tokens.joinToString(" ") { "#$it" }
        }

        fun parseHashtagList(raw: String): List<String> {
            return raw.split(Regex("[\\s,]+"))
                .map { it.trim().trimStart('#').replace(Regex("[^a-zA-Z0-9_]"), "") }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
                .map { "#$it" }
        }

        fun accountIdFromEmail(email: String): String {
            val clean = email.trim().lowercase()
            val digest = MessageDigest.getInstance("SHA-256")
            val hex = digest.digest(clean.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            return "usr_${hex.take(24)}"
        }

        fun hashPasswordOnly(password: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            return digest.digest("lumina_salt:$password".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }
    }
}
