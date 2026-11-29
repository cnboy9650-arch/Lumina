package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen CameraX-integrated 24-hour Story Capture & Composer Dialog.
 * - Live CameraX preview with pinch-to-zoom, front/back lens flip, and flash mode toggle
 * - Zero-permission Android Photo Picker gallery import
 * - Graceful permission-denied and camera-unavailable fallback UI
 * - Instant transition to full-bleed Story Review with caption, Find Location, and HD upload
 */
@Composable
fun StoryCameraScreenDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onPublishStory: (
        imageJpegBytes: ByteArray,
        fallbackBase64: String,
        caption: String,
        locationTag: String
    ) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraPermissionRequested by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraPermissionRequested = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !cameraPermissionRequested) {
            cameraPermissionRequested = true
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // CameraX state
    var useFrontCamera by remember { mutableStateOf(false) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var isDecoding by remember { mutableStateOf(false) }
    var currentZoomRatio by remember { mutableFloatStateOf(1f) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureUseCase by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    // Story draft state
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var captionInput by remember { mutableStateOf("") }
    var locationInput by remember { mutableStateOf("") }
    var showLocationFinder by remember { mutableStateOf(false) }

    // Shutter flash & button spring animation
    val shutterFlashAlpha = remember { Animatable(0f) }
    val shutterScale by animateFloatAsState(
        targetValue = if (isCapturing) 0.86f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shutterScale"
    )

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isDecoding = true
            scope.launch {
                val bmp = ImageUtils.loadBitmapFromUri(context, uri, maxDimension = 2048)
                capturedBitmap = bmp
                isDecoding = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraProviderRef?.unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    val takePhoto: () -> Unit = {
        val capture = imageCaptureUseCase
        if (capture != null && !isCapturing && !isDecoding) {
            isCapturing = true
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            scope.launch {
                shutterFlashAlpha.snapTo(0.85f)
                shutterFlashAlpha.animateTo(0f, tween(220))
            }
            val outputFile = ImageUtils.createCameraTempFile(context)
            val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
            capture.flashMode = flashMode
            capture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        scope.launch {
                            isDecoding = true
                            val decoded = ImageUtils.loadBitmapFromFile(outputFile, maxDimension = 2048)
                            val finalBmp = if (decoded != null && useFrontCamera) {
                                withContext(Dispatchers.Default) {
                                    ImageUtils.transformCapturedBitmap(decoded, mirrorHorizontally = true)
                                }
                            } else {
                                decoded
                            }
                            capturedBitmap = finalBmp
                            isDecoding = false
                            isCapturing = false
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        isCapturing = false
                        cameraError = exception.localizedMessage ?: "Capture failed. Try gallery instead."
                    }
                }
            )
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(enabled = !isSaving) {
            if (capturedBitmap != null) {
                capturedBitmap = null
            } else {
                onDismiss()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("story_camera_screen")
        ) {
            AnimatedContent(
                targetState = capturedBitmap != null,
                transitionSpec = {
                    (fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.96f)) togetherWith
                        (fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.98f))
                },
                label = "storyCameraStageTransition",
                modifier = Modifier.fillMaxSize()
            ) { hasPreview ->
                if (!hasPreview) {
                    // ===============================================================
                    // STAGE 1: LIVE CAMERAX VIEWFINDER
                    // ===============================================================
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (hasCameraPermission && cameraError == null) {
                            val previewView = remember {
                                PreviewView(context).apply {
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                }
                            }

                            LaunchedEffect(useFrontCamera, hasCameraPermission) {
                                val providerFuture = ProcessCameraProvider.getInstance(context)
                                providerFuture.addListener(
                                    {
                                        try {
                                            val provider = providerFuture.get()
                                            cameraProviderRef = provider

                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = previewView.surfaceProvider
                                            }
                                            val capture = ImageCapture.Builder()
                                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                                .setFlashMode(flashMode)
                                                .build()

                                            val preferredSelector = if (useFrontCamera) {
                                                CameraSelector.DEFAULT_FRONT_CAMERA
                                            } else {
                                                CameraSelector.DEFAULT_BACK_CAMERA
                                            }
                                            val selector = when {
                                                provider.hasCamera(preferredSelector) -> preferredSelector
                                                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                                                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                                                else -> null
                                            }

                                            if (selector == null) {
                                                cameraError = "No camera found on this device. Choose a photo from your gallery."
                                                return@addListener
                                            }

                                            provider.unbindAll()
                                            val camera = provider.bindToLifecycle(
                                                lifecycleOwner,
                                                selector,
                                                preview,
                                                capture
                                            )
                                            boundCamera = camera
                                            imageCaptureUseCase = capture
                                            currentZoomRatio = 1f
                                            cameraError = null
                                        } catch (e: Exception) {
                                            cameraError = e.localizedMessage
                                                ?: "Camera unavailable right now. Pick a photo from gallery."
                                        }
                                    },
                                    ContextCompat.getMainExecutor(context)
                                )
                            }

                            AndroidView(
                                factory = { previewView },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(boundCamera) {
                                        detectTransformGestures { _, _, zoomChange, _ ->
                                            val cam = boundCamera ?: return@detectTransformGestures
                                            val zoomState = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures
                                            val nextZoom = (currentZoomRatio * zoomChange).coerceIn(
                                                zoomState.minZoomRatio,
                                                zoomState.maxZoomRatio.coerceAtMost(6f)
                                            )
                                            currentZoomRatio = nextZoom
                                            cam.cameraControl.setZoomRatio(nextZoom)
                                        }
                                    }
                                    .testTag("story_camera_preview")
                            )
                        } else {
                            // Graceful Permission Denied or No-Camera Fallback Card
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF10141C), Color(0xFF1A2232), Color(0xFF0E1117))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape)
                                            .background(colorScheme.primary.copy(alpha = 0.2f))
                                            .border(1.5.dp, colorScheme.primary.copy(alpha = 0.6f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CameraAlt,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                    Text(
                                        text = if (!hasCameraPermission) "Camera Access" else "Camera Ready in Gallery",
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = cameraError
                                            ?: "Allow camera access to capture 24-hour stories directly, or pick any photo from your gallery.",
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontSize = 13.5.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    if (!hasCameraPermission) {
                                        Button(
                                            onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colorScheme.primary,
                                                contentColor = colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("story_grant_camera_permission_button")
                                        ) {
                                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Enable Camera", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            galleryPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("story_fallback_gallery_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PhotoLibrary,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Choose from Gallery", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        // Subtle Top & Bottom Gradient Scrims
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                    )
                                )
                        )

                        // Shutter flash overlay
                        if (shutterFlashAlpha.value > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.White.copy(alpha = shutterFlashAlpha.value))
                            )
                        }

                        // Top Camera Bar (Close, 24h Story badge, Flash Toggle)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { if (!isSaving) onDismiss() },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .testTag("close_create_story_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Story Camera",
                                    tint = Color.White
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFFFFD54F),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "24h Story",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    flashMode = when (flashMode) {
                                        ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                                        ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                                        else -> ImageCapture.FLASH_MODE_OFF
                                    }
                                    imageCaptureUseCase?.flashMode = flashMode
                                },
                                enabled = hasCameraPermission && cameraError == null && !useFrontCamera,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .testTag("story_camera_flash_button")
                            ) {
                                Icon(
                                    imageVector = when (flashMode) {
                                        ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn
                                        ImageCapture.FLASH_MODE_AUTO -> Icons.Rounded.FlashAuto
                                        else -> Icons.Rounded.FlashOff
                                    },
                                    contentDescription = "Toggle Flash",
                                    tint = if (flashMode == ImageCapture.FLASH_MODE_ON) Color(0xFFFFD54F) else Color.White
                                )
                            }
                        }

                        // Bottom Camera Controls: Gallery • Shutter • Flip Camera
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 28.dp, vertical = 26.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Gallery Picker
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = !isCapturing && !isDecoding) {
                                        galleryPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("story_pick_gallery_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = "Choose from Gallery",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            // Tactile Shutter Button
                            Box(
                                modifier = Modifier
                                    .size(82.dp)
                                    .graphicsLayer {
                                        scaleX = shutterScale
                                        scaleY = shutterScale
                                    }
                                    .clip(CircleShape)
                                    .border(4.dp, Color.White, CircleShape)
                                    .padding(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (hasCameraPermission && cameraError == null) Color.White
                                        else Color.White.copy(alpha = 0.4f)
                                    )
                                    .clickable(enabled = hasCameraPermission && cameraError == null && !isCapturing && !isDecoding) {
                                        takePhoto()
                                    }
                                    .testTag("story_capture_camera_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isCapturing || isDecoding) {
                                    CircularProgressIndicator(
                                        color = colorScheme.primary,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            // Flip Front / Back Camera
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = hasCameraPermission && cameraError == null && !isCapturing) {
                                        useFrontCamera = !useFrontCamera
                                    }
                                    .testTag("story_camera_flip_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Cameraswitch,
                                        contentDescription = "Switch Camera",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // ===============================================================
                    // STAGE 2: FULL-BLEED STORY PREVIEW, CAPTION & LOCATION COMPOSER
                    // ===============================================================
                    val bmp = capturedBitmap
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Captured story photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Subtle Scrims for readability
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                    )
                                )
                        )

                        // Top Bar: Retake + Location Badge + Close
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = !isSaving) { capturedBitmap = null }
                                    .testTag("story_retake_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Retake",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Retake",
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (locationInput.isNotBlank()) colorScheme.primary.copy(alpha = 0.9f)
                                else Color.Black.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = !isSaving) { showLocationFinder = true }
                                    .testTag("story_find_location_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (locationInput.isNotBlank()) Icons.Rounded.LocationOn else Icons.Rounded.MyLocation,
                                        contentDescription = "Find Location",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = locationInput.ifBlank { "Location" },
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            IconButton(
                                onClick = { if (!isSaving) onDismiss() },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.52f))
                                    .testTag("close_story_preview_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = Color.White
                                )
                            }
                        }

                        // Bottom Overlay: Caption input + Share Story CTA
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .imePadding()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = captionInput,
                                onValueChange = { if (it.length <= 260) captionInput = it },
                                placeholder = {
                                    Text(
                                        text = "Add a caption...",
                                        color = Color.White.copy(alpha = 0.7f)
                                    )
                                },
                                maxLines = 3,
                                shape = RoundedCornerShape(18.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = Color.Black.copy(alpha = 0.52f),
                                    unfocusedContainerColor = Color.Black.copy(alpha = 0.42f),
                                    focusedBorderColor = Color.White.copy(alpha = 0.8f),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                                    cursorColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("story_caption_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        galleryPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier.height(50.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = "Change Photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Button(
                                    onClick = {
                                        val activeBmp = capturedBitmap ?: return@Button
                                        scope.launch {
                                            val (jpegBytes, fallbackBase64) = withContext(Dispatchers.Default) {
                                                val jpeg = ImageUtils.bitmapToJpegBytes(
                                                    activeBmp,
                                                    maxDimension = 2048,
                                                    quality = 95
                                                )
                                                val b64 = ImageUtils.jpegBytesToBestQualityBase64(
                                                    jpeg,
                                                    maxBase64Chars = 720_000
                                                )
                                                jpeg to b64
                                            }
                                            onPublishStory(jpegBytes, fallbackBase64, captionInput, locationInput)
                                        }
                                    },
                                    enabled = capturedBitmap != null && !isSaving,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colorScheme.primary,
                                        contentColor = colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("publish_story_button")
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(
                                            color = colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Sharing...", fontWeight = FontWeight.Bold)
                                    } else {
                                        Text("Share Story", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Loading indicator overlay while decoding gallery/camera bitmap
            AnimatedVisibility(
                visible = isDecoding && capturedBitmap == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Preparing photo...",
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    if (showLocationFinder) {
        FindLocationBottomSheet(
            initialLocation = locationInput,
            onDismiss = { showLocationFinder = false },
            onLocationSelected = { chosen -> locationInput = chosen }
        )
    }
}
