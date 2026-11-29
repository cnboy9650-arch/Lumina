package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ImageUtils
import com.example.data.LuminaAspectRatio
import com.example.data.LuminaRepository
import com.example.data.UserProfile
import com.example.ui.theme.LuminaEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class UploadWizardStep(val stepNumber: Int, val shortTitle: String) {
    SELECT_PHOTO(1, "New Post"),
    CROP_ADJUST(2, "Crop"),
    CAPTION_DETAILS(3, "Details"),
    PUBLISHING(4, "Posting")
}

private class SelectedPhotoDraft(
    val sourceBitmap: Bitmap,
    val sourceLabel: String = "Gallery",
    var zoomScale: Float = 1f,
    var normOffsetX: Float = 0f,
    var normOffsetY: Float = 0f,
    var rotationDegrees: Float = 0f,
    var matrixSnapshot: CropMatrixSnapshot? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadScreen(
    profile: UserProfile,
    viewModel: LuminaViewModel,
    onBackToHome: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var currentStep by remember { mutableStateOf(UploadWizardStep.SELECT_PHOTO) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val uploadProgress by viewModel.uploadProgress.collectAsState()
    val uploadStatusLabel by viewModel.uploadStatusLabel.collectAsState()
    val uploadError by viewModel.uploadError.collectAsState()
    val uploadSuccess by viewModel.uploadSuccess.collectAsState()
    val registeredUsers by viewModel.registeredUsersState.collectAsState()

    BackHandler {
        when (currentStep) {
            UploadWizardStep.SELECT_PHOTO -> {
                viewModel.resetUploadState()
                onBackToHome()
            }
            UploadWizardStep.CROP_ADJUST -> currentStep = UploadWizardStep.SELECT_PHOTO
            UploadWizardStep.CAPTION_DETAILS -> currentStep = UploadWizardStep.CROP_ADJUST
            UploadWizardStep.PUBLISHING -> {
                if (uploadError != null) {
                    viewModel.resetUploadState()
                    currentStep = UploadWizardStep.CAPTION_DETAILS
                }
            }
        }
    }

    val photoDrafts = remember { mutableStateListOf<SelectedPhotoDraft>() }
    var activePhotoIndex by remember { mutableIntStateOf(0) }
    var isDecodingMedia by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Post vs Reel mode preset
    var isReelMode by remember { mutableStateOf(false) }

    // Crop state for active photo in Step 2
    var selectedAspectRatio by remember { mutableStateOf(LuminaAspectRatio.RATIO_1_1) }
    var currentZoom by remember { mutableFloatStateOf(1f) }
    var currentPanX by remember { mutableFloatStateOf(0f) }
    var currentPanY by remember { mutableFloatStateOf(0f) }
    var currentRotation by remember { mutableFloatStateOf(0f) }
    var isCropGesturing by remember { mutableStateOf(false) }

    // Cropped outputs produced when advancing Step 2 -> Step 3 (highest-quality JPEG bytes)
    val croppedBitmaps = remember { mutableStateListOf<Bitmap>() }
    val croppedJpegBytesList = remember { mutableStateListOf<ByteArray>() }
    var isCroppingBitmaps by remember { mutableStateOf(false) }

    // Step 3 fields
    var captionInput by remember { mutableStateOf("") }
    var hashtagsInput by remember { mutableStateOf("") }
    var locationInput by remember { mutableStateOf("") }
    var showFindLocationSheet by remember { mutableStateOf(false) }
    val taggedUsers = remember { mutableStateListOf<UserProfile>() }
    var inviteRequestType by remember { mutableStateOf("COLLABORATION") } // COLLABORATION or MENTION
    var showTagPeopleSelector by remember { mutableStateOf(false) }
    var allowComments by remember { mutableStateOf(true) }

    val parsedHashtags = remember(hashtagsInput) {
        LuminaRepository.parseHashtagList(hashtagsInput)
    }

    val syncActiveDraftCropState: (Int) -> Unit = { idx ->
        val draft = photoDrafts.getOrNull(idx)
        if (draft != null) {
            currentZoom = draft.zoomScale
            currentPanX = draft.normOffsetX
            currentPanY = draft.normOffsetY
            currentRotation = draft.rotationDegrees
        }
    }

    val saveCurrentDraftCropState = {
        val draft = photoDrafts.getOrNull(activePhotoIndex)
        if (draft != null) {
            draft.zoomScale = currentZoom
            draft.normOffsetX = currentPanX
            draft.normOffsetY = currentPanY
            draft.rotationDegrees = currentRotation
        }
    }

    // 1. Camera Capture Launcher (Zero-permission via FileProvider + TakePicture)
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        if (success && capturedUri != null) {
            isDecodingMedia = true
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    ImageUtils.loadBitmapFromUri(context, capturedUri, maxDimension = 2048)
                }
                if (bmp != null) {
                    photoDrafts.clear()
                    photoDrafts.add(SelectedPhotoDraft(sourceBitmap = bmp, sourceLabel = "Camera"))
                    activePhotoIndex = 0
                    syncActiveDraftCropState(0)
                }
                isDecodingMedia = false
            }
        }
    }

    val launchCamera = {
        val uri = ImageUtils.createCameraTempUri(context)
        pendingCameraUri = uri
        cameraCaptureLauncher.launch(uri)
    }

    // 2. Single Gallery Picker
    val singleGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isDecodingMedia = true
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    ImageUtils.loadBitmapFromUri(context, uri, maxDimension = 2048)
                }
                if (bmp != null) {
                    photoDrafts.clear()
                    photoDrafts.add(SelectedPhotoDraft(sourceBitmap = bmp))
                    activePhotoIndex = 0
                    syncActiveDraftCropState(0)
                }
                isDecodingMedia = false
            }
        }
    }

    // 3. Multiple Gallery Picker (up to 5 photos)
    val multiGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            isDecodingMedia = true
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        ImageUtils.loadBitmapFromUri(context, uri, maxDimension = 2048)
                    }
                }
                if (decoded.isNotEmpty()) {
                    photoDrafts.clear()
                    decoded.forEach { bmp ->
                        photoDrafts.add(SelectedPhotoDraft(sourceBitmap = bmp))
                    }
                    activePhotoIndex = 0
                    syncActiveDraftCropState(0)
                }
                isDecodingMedia = false
            }
        }
    }

    val proceedToCaptionStep = {
        saveCurrentDraftCropState()
        isCroppingBitmaps = true
        scope.launch {
            val pairs = withContext(Dispatchers.Default) {
                photoDrafts.map { draft ->
                    val snapshot = draft.matrixSnapshot
                    val cropped = if (snapshot != null && snapshot.viewportWidth > 1f && snapshot.viewportHeight > 1f) {
                        ImageUtils.cropBitmapWithMatrix(
                            source = draft.sourceBitmap,
                            matrixValues = snapshot.toFloatArray(),
                            viewportWidth = snapshot.viewportWidth,
                            viewportHeight = snapshot.viewportHeight,
                            aspectRatio = selectedAspectRatio.ratioFloat,
                            outputMaxDimension = 1440,
                            rotationDegrees = draft.rotationDegrees
                        )
                    } else {
                        ImageUtils.cropAndScaleBitmap(
                            source = draft.sourceBitmap,
                            zoom = draft.zoomScale,
                            offsetXNormalized = draft.normOffsetX,
                            offsetYNormalized = draft.normOffsetY,
                            aspectRatio = selectedAspectRatio.ratioFloat,
                            outputMaxDimension = 1440,
                            rotationDegrees = draft.rotationDegrees
                        )
                    }
                    val jpegBytes = ImageUtils.bitmapToJpegBytes(cropped, maxDimension = 1440, quality = 95)
                    cropped to jpegBytes
                }
            }
            croppedBitmaps.clear()
            croppedJpegBytesList.clear()
            pairs.forEach { pair ->
                croppedBitmaps.add(pair.first)
                croppedJpegBytesList.add(pair.second)
            }
            isCroppingBitmaps = false
            currentStep = UploadWizardStep.CAPTION_DETAILS
        }
    }

    val publishNow = {
        if (croppedJpegBytesList.isNotEmpty()) {
            currentStep = UploadWizardStep.PUBLISHING
            val primaryImageBytes = croppedJpegBytesList.first()
            viewModel.publishPhotoPost(
                currentProfile = profile,
                imageJpegBytes = primaryImageBytes,
                caption = captionInput,
                hashtags = LuminaRepository.normalizeHashtags(hashtagsInput),
                locationTag = locationInput,
                taggedUsernames = taggedUsers.joinToString(",") { it.username },
                aspectRatioLabel = selectedAspectRatio.label,
                commentsEnabled = allowComments,
                collaborators = taggedUsers.toList(),
                requestType = inviteRequestType,
                onPublished = {
                    viewModel.resetUploadState()
                    onBackToHome()
                }
            )
        }
    }

    val stepProgress by animateFloatAsState(
        targetValue = currentStep.stepNumber / 4f,
        label = "uploadWizardProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Spacious Top Wizard Header Bar (Never wraps text vertically)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (currentStep != UploadWizardStep.PUBLISHING || uploadError != null) {
                        IconButton(
                            onClick = {
                                when (currentStep) {
                                    UploadWizardStep.SELECT_PHOTO -> {
                                        viewModel.resetUploadState()
                                        onBackToHome()
                                    }
                                    UploadWizardStep.CROP_ADJUST -> {
                                        saveCurrentDraftCropState()
                                        currentStep = UploadWizardStep.SELECT_PHOTO
                                    }
                                    UploadWizardStep.CAPTION_DETAILS -> {
                                        currentStep = UploadWizardStep.CROP_ADJUST
                                    }
                                    UploadWizardStep.PUBLISHING -> {
                                        viewModel.resetUploadState()
                                        currentStep = UploadWizardStep.CAPTION_DETAILS
                                    }
                                }
                            },
                            modifier = Modifier.testTag("upload_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = colorScheme.onSurface
                            )
                        }
                    }

                    Text(
                        text = currentStep.shortTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    when (currentStep) {
                        UploadWizardStep.SELECT_PHOTO -> {
                            Button(
                                onClick = {
                                    syncActiveDraftCropState(activePhotoIndex)
                                    currentStep = UploadWizardStep.CROP_ADJUST
                                },
                                enabled = photoDrafts.isNotEmpty() && !isDecodingMedia,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("upload_step1_next_button")
                            ) {
                                Text("Next", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        UploadWizardStep.CROP_ADJUST -> {
                            Button(
                                onClick = { proceedToCaptionStep() },
                                enabled = photoDrafts.isNotEmpty() && !isCroppingBitmaps,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("upload_step2_next_button")
                            ) {
                                if (isCroppingBitmaps) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Next", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        UploadWizardStep.CAPTION_DETAILS -> {
                            Button(
                                onClick = { publishNow() },
                                enabled = croppedJpegBytesList.isNotEmpty() && uploadProgress == null && !uploadSuccess,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("publish_post_button")
                            ) {
                                Text("Share", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }

                        UploadWizardStep.PUBLISHING -> {}
                    }
                }

                LinearProgressIndicator(
                    progress = { stepProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = colorScheme.primary,
                    trackColor = colorScheme.surfaceVariant
                )
            }
        }

        // Main Wizard Body with smooth directional slide + fade transition
        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                val movingForward = targetState.stepNumber >= initialState.stepNumber
                if (movingForward) {
                    (slideInHorizontally(tween(260)) { it / 5 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220)) { -it / 6 } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(tween(260)) { -it / 5 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220)) { it / 6 } + fadeOut(tween(180)))
                }
            },
            label = "uploadWizardContent"
        ) { step ->
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .verticalScroll(
                        state = scrollState,
                        enabled = !(step == UploadWizardStep.CROP_ADJUST && isCropGesturing)
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .padding(bottom = 114.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (step) {
                    // =======================================================
                    // STEP 1: SELECT MEDIA (POST / REEL + CAMERA & GALLERY)
                    // =======================================================
                    UploadWizardStep.SELECT_PHOTO -> {
                        // Post vs Reel Mode Switcher
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colorScheme.surfaceVariant)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (!isReelMode) colorScheme.surface else Color.Transparent,
                                shadowElevation = if (!isReelMode) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        isReelMode = false
                                        selectedAspectRatio = LuminaAspectRatio.RATIO_1_1
                                    }
                                    .testTag("upload_mode_post")
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = null,
                                        tint = if (!isReelMode) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Post",
                                        color = if (!isReelMode) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                                        fontWeight = if (!isReelMode) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isReelMode) colorScheme.surface else Color.Transparent,
                                shadowElevation = if (isReelMode) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        isReelMode = true
                                        selectedAspectRatio = LuminaAspectRatio.RATIO_9_16
                                    }
                                    .testTag("upload_mode_reel")
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = if (isReelMode) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Reel",
                                        color = if (isReelMode) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                                        fontWeight = if (isReelMode) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Preview Card
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(24.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 280.dp, max = 380.dp)
                                    .aspectRatio(if (isReelMode) 0.72f else 1f, matchHeightConstraintsFirst = true),
                                contentAlignment = Alignment.Center
                            ) {
                                val currentDraft = photoDrafts.getOrNull(activePhotoIndex)
                                if (isDecodingMedia) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = colorScheme.primary)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Loading media...",
                                            color = colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                } else if (currentDraft != null) {
                                    Image(
                                        bitmap = currentDraft.sourceBitmap.asImageBitmap(),
                                        contentDescription = "Selected photo preview",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black)
                                    )

                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.72f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(12.dp)
                                            .clickable {
                                                photoDrafts.removeAt(activePhotoIndex)
                                                activePhotoIndex = activePhotoIndex.coerceAtMost((photoDrafts.size - 1).coerceAtLeast(0))
                                            }
                                            .testTag("remove_selected_photo_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove Photo",
                                            tint = Color.White,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable {
                                                singleGalleryPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                            .testTag("tap_to_pick_gallery_card"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_empty_canvas_art),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            alpha = 0.28f,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(68.dp)
                                                    .clip(CircleShape)
                                                    .background(colorScheme.surface.copy(alpha = 0.92f))
                                                    .border(1.dp, colorScheme.outline.copy(alpha = 0.6f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (isReelMode) Icons.Rounded.CameraAlt else Icons.Rounded.PhotoLibrary,
                                                    contentDescription = null,
                                                    tint = colorScheme.primary,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Text(
                                                text = "Select a photo",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Choose from gallery or take a photo",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Action Buttons Row: Gallery (primary), Camera, Multi (Always single-line, spacious, never wraps!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    singleGalleryPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1.1f)
                                    .height(48.dp)
                                    .testTag("pick_gallery_photo_button")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Gallery", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }

                            OutlinedButton(
                                onClick = { launchCamera() },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("capture_camera_photo_button")
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Camera", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            }

                            OutlinedButton(
                                onClick = {
                                    multiGalleryPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(48.dp)
                                    .testTag("pick_multiple_photos_button")
                            ) {
                                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Multi", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            }
                        }

                        if (photoDrafts.isNotEmpty()) {
                            if (photoDrafts.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    photoDrafts.forEachIndexed { idx, draft ->
                                        val isSelected = idx == activePhotoIndex
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .border(
                                                    width = if (isSelected) 2.5.dp else 1.dp,
                                                    color = if (isSelected) colorScheme.primary else colorScheme.outline,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable { activePhotoIndex = idx }
                                        ) {
                                            Image(
                                                bitmap = draft.sourceBitmap.asImageBitmap(),
                                                contentDescription = "Photo ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    syncActiveDraftCropState(activePhotoIndex)
                                    currentStep = UploadWizardStep.CROP_ADJUST
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Text("Next", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    // =======================================================
                    // STEP 2: INSTAGRAM-STYLE HAND/FINGER CROP & RATIO PICKER
                    // =======================================================
                    UploadWizardStep.CROP_ADJUST -> {
                        // Horizontally scrollable Ratio Selector (Zero text wrapping!)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Aspect Ratio",
                                style = MaterialTheme.typography.titleSmall,
                                color = colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LuminaAspectRatio.entries.forEach { ratio ->
                                    val isSelected = selectedAspectRatio == ratio
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedAspectRatio = ratio
                                            currentPanX = 0f
                                            currentPanY = 0f
                                            photoDrafts.forEach { it.matrixSnapshot = null }
                                        },
                                        label = {
                                            Text(
                                                text = "${ratio.displayTitle} ${ratio.label}",
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colorScheme.primary,
                                            selectedLabelColor = colorScheme.onPrimary,
                                            containerColor = colorScheme.surfaceVariant,
                                            labelColor = colorScheme.onSurface
                                        ),
                                        modifier = Modifier.testTag("aspect_ratio_chip_${ratio.label}")
                                    )
                                }
                            }
                        }

                        if (photoDrafts.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                photoDrafts.forEachIndexed { idx, draft ->
                                    val isSelected = idx == activePhotoIndex
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) colorScheme.primary else colorScheme.outline,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                saveCurrentDraftCropState()
                                                activePhotoIndex = idx
                                                syncActiveDraftCropState(idx)
                                            }
                                    ) {
                                        Image(
                                            bitmap = draft.sourceBitmap.asImageBitmap(),
                                            contentDescription = "Photo ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }

                        val activeDraft = photoDrafts.getOrNull(activePhotoIndex)
                        if (activeDraft != null) {
                            InteractiveImageCropEditor(
                                sourceBitmap = activeDraft.sourceBitmap,
                                aspectRatio = selectedAspectRatio.ratioFloat,
                                zoom = currentZoom,
                                onZoomChange = { newZoom ->
                                    currentZoom = newZoom
                                    activeDraft.zoomScale = newZoom
                                },
                                offsetX = currentPanX,
                                onOffsetXChange = { newX ->
                                    currentPanX = newX
                                    activeDraft.normOffsetX = newX
                                },
                                offsetY = currentPanY,
                                onOffsetYChange = { newY ->
                                    currentPanY = newY
                                    activeDraft.normOffsetY = newY
                                },
                                rotationDegrees = currentRotation,
                                onRotationChange = { newDeg ->
                                    currentRotation = newDeg
                                    activeDraft.rotationDegrees = newDeg
                                    activeDraft.matrixSnapshot = null
                                },
                                showCircularGuide = false,
                                onGestureActiveChange = { active ->
                                    isCropGesturing = active
                                },
                                onMatrixSnapshotChange = { snapshot ->
                                    activeDraft.matrixSnapshot = snapshot
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    saveCurrentDraftCropState()
                                    currentStep = UploadWizardStep.SELECT_PHOTO
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Back", maxLines = 1, softWrap = false)
                            }

                            Button(
                                onClick = { proceedToCaptionStep() },
                                enabled = !isCroppingBitmaps,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp)
                            ) {
                                Text("Next", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    // =======================================================
                    // STEP 3: CAPTION, #HASHTAGS, LOCATION, COLLAB / MENTIONS
                    // =======================================================
                    UploadWizardStep.CAPTION_DETAILS -> {
                        // Compact Cropped Thumbnail + Caption Card
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                val firstPreview = croppedBitmaps.firstOrNull()
                                if (firstPreview != null) {
                                    Image(
                                        bitmap = firstPreview.asImageBitmap(),
                                        contentDescription = "Cropped thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
                                    )
                                }
                                OutlinedTextField(
                                    value = captionInput,
                                    onValueChange = { if (it.length <= 1000) captionInput = it },
                                    label = { Text("Caption") },
                                    placeholder = { Text("Write a caption...") },
                                    minLines = 3,
                                    maxLines = 5,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("upload_caption_input")
                                )
                            }
                        }

                        // Hashtags Input with Live # Preview Chips
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = hashtagsInput,
                                    onValueChange = { if (it.length <= 300) hashtagsInput = it },
                                    label = { Text("Hashtags") },
                                    placeholder = { Text("#photography #sunset #travel") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Tag,
                                            contentDescription = "Hashtags",
                                            tint = colorScheme.primary
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("upload_hashtags_input")
                                )

                                // Always display formatted #hashtags chips live
                                if (parsedHashtags.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        parsedHashtags.forEach { tag ->
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = colorScheme.primary.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = tag,
                                                    color = colorScheme.primary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Location Field with interactive Find Location Picker
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = locationInput,
                                        onValueChange = { if (it.length <= 120) locationInput = it },
                                        label = { Text("Location") },
                                        placeholder = { Text("City, landmark, or place") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.LocationOn,
                                                contentDescription = "Location",
                                                tint = colorScheme.primary
                                            )
                                        },
                                        trailingIcon = if (locationInput.isNotBlank()) {
                                            {
                                                IconButton(onClick = { locationInput = "" }) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Clear location",
                                                        tint = colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("upload_location_input")
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colorScheme.primary.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showFindLocationSheet = true }
                                        .testTag("upload_find_location_button")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MyLocation,
                                            contentDescription = "Find Location",
                                            tint = colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Find Location",
                                            color = colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        // Invite Collaborators & Mentions Card (Sends real-time Firestore Requests!)
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showTagPeopleSelector = !showTagPeopleSelector }
                                        .padding(vertical = 4.dp)
                                        .testTag("upload_invite_collaborators_row"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GroupAdd,
                                            contentDescription = null,
                                            tint = colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Collaborators & Mentions",
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.onSurface,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Text(
                                        text = if (showTagPeopleSelector) "Done" else "Invite",
                                        color = colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                // Invite Type Chips: Collaborate vs Mention
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = inviteRequestType == "COLLABORATION",
                                        onClick = { inviteRequestType = "COLLABORATION" },
                                        label = {
                                            Text("Collaboration", maxLines = 1, softWrap = false)
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colorScheme.primary,
                                            selectedLabelColor = colorScheme.onPrimary
                                        )
                                    )
                                    FilterChip(
                                        selected = inviteRequestType == "MENTION",
                                        onClick = { inviteRequestType = "MENTION" },
                                        label = {
                                            Text("Mention", maxLines = 1, softWrap = false)
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colorScheme.primary,
                                            selectedLabelColor = colorScheme.onPrimary
                                        )
                                    )
                                }

                                if (taggedUsers.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        taggedUsers.forEach { user ->
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = colorScheme.primary.copy(alpha = 0.14f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "@${user.username}",
                                                        color = colorScheme.primary,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Remove @${user.username}",
                                                        tint = colorScheme.primary,
                                                        modifier = Modifier
                                                            .size(14.dp)
                                                            .clickable { taggedUsers.remove(user) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = showTagPeopleSelector) {
                                    val availablePeers = registeredUsers.filter {
                                        it.userId != profile.userId && it.username.isNotBlank()
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.6f))
                                        if (availablePeers.isEmpty()) {
                                            Text(
                                                text = "No users available.",
                                                color = colorScheme.onSurfaceVariant,
                                                fontSize = 12.sp
                                            )
                                        } else {
                                            availablePeers.take(15).forEach { peer ->
                                                val alreadyInvited = taggedUsers.any { it.userId == peer.userId }
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(
                                                            if (alreadyInvited) colorScheme.primary.copy(alpha = 0.1f)
                                                            else colorScheme.surface
                                                        )
                                                        .clickable {
                                                            if (alreadyInvited) {
                                                                taggedUsers.removeAll { it.userId == peer.userId }
                                                            } else {
                                                                taggedUsers.add(peer)
                                                            }
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    LuminaAvatar(
                                                        avatarData = peer.avatarBase64,
                                                        displayName = peer.displayName.ifBlank { peer.username },
                                                        size = 34.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = peer.displayName.ifBlank { peer.username },
                                                            color = colorScheme.onSurface,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 13.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "@${peer.username}",
                                                            color = colorScheme.onSurfaceVariant,
                                                            fontSize = 11.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = if (alreadyInvited) "Invited" else "Add",
                                                        color = if (alreadyInvited) LuminaEmerald else colorScheme.primary,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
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

                        // Allow Comments Switch
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(18.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Allow Comments",
                                    color = colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = allowComments,
                                    onCheckedChange = { allowComments = it }
                                )
                            }
                        }

                        Button(
                            onClick = { publishNow() },
                            enabled = croppedJpegBytesList.isNotEmpty() && uploadProgress == null && !uploadSuccess,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.primary,
                                contentColor = colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("publish_post_bottom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Share",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // =======================================================
                    // STEP 4: FIREBASE STORAGE UPLOAD & FIRESTORE PUBLISHING
                    // =======================================================
                    UploadWizardStep.PUBLISHING -> {
                        Card(
                            shape = RoundedCornerShape(26.dp),
                            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colorScheme.outline, RoundedCornerShape(26.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                val uploadThumb = croppedBitmaps.firstOrNull()
                                if (uploadThumb != null) {
                                    Image(
                                        bitmap = uploadThumb.asImageBitmap(),
                                        contentDescription = "Uploading photo preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(96.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .border(1.5.dp, colorScheme.outline, RoundedCornerShape(18.dp))
                                    )
                                }

                                if (uploadSuccess) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Published",
                                        tint = LuminaEmerald,
                                        modifier = Modifier.size(56.dp)
                                    )
                                    Text(
                                        text = "Post shared",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Your post is now live.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                } else if (uploadError != null) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = "Upload failed",
                                        tint = colorScheme.error,
                                        modifier = Modifier.size(52.dp)
                                    )
                                    Text(
                                        text = "Upload Failed",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = uploadError.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.resetUploadState()
                                                currentStep = UploadWizardStep.CAPTION_DETAILS
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("upload_error_back_button")
                                        ) {
                                            Text("Back", maxLines = 1, softWrap = false)
                                        }
                                        Button(
                                            onClick = { publishNow() },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colorScheme.primary,
                                                contentColor = colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("upload_error_retry_button")
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Retry", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                } else {
                                    val safeProgress = (uploadProgress ?: 0.1f).coerceIn(0f, 1f)
                                    val progressPercent = (safeProgress * 100f).toInt()
                                    CircularProgressIndicator(
                                        color = colorScheme.primary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = uploadStatusLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    LinearProgressIndicator(
                                        progress = { safeProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(CircleShape),
                                        color = colorScheme.primary,
                                        trackColor = colorScheme.surface
                                    )
                                    Text(
                                        text = "$progressPercent% complete",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFindLocationSheet) {
        FindLocationBottomSheet(
            initialLocation = locationInput,
            onDismiss = { showFindLocationSheet = false },
            onLocationSelected = { selectedPlace ->
                locationInput = selectedPlace
            }
        )
    }
}
