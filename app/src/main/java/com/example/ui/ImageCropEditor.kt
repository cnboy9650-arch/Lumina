package com.example.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

/**
 * Dedicated 2D Transformation Matrix & Spring-Physics Image Cropper:
 * - Backed by [CropMatrixController] using native [android.graphics.Matrix] affine operations
 * - Direct GPU Canvas matrix rendering guarantees 100% WYSIWYG parity with [ImageUtils.cropBitmapWithMatrix]
 * - Elastic rubber-band overscroll & over-zoom during touch, settling via spring physics & fling velocity
 * - Smooth spring transitions on double-tap zoom, +/- zoom steps, aspect ratio morphs, and reset
 * - Releases parent scroll containers cleanly while fingers interact with the crop viewport
 */
@Composable
fun InteractiveImageCropEditor(
    sourceBitmap: Bitmap,
    aspectRatio: Float,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    offsetX: Float,
    onOffsetXChange: (Float) -> Unit,
    offsetY: Float,
    onOffsetYChange: (Float) -> Unit,
    rotationDegrees: Float = 0f,
    onRotationChange: ((Float) -> Unit)? = null,
    showCircularGuide: Boolean = false,
    onGestureActiveChange: (Boolean) -> Unit = {},
    onMatrixSnapshotChange: (CropMatrixSnapshot) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val rotatedBitmap = remember(sourceBitmap, rotationDegrees) {
        if (rotationDegrees % 360f == 0f) sourceBitmap
        else ImageUtils.rotateBitmap(sourceBitmap, rotationDegrees)
    }

    val controller = remember(sourceBitmap) {
        CropMatrixController(minZoomMultiplier = 1f, maxZoomMultiplier = 5f)
    }

    val renderMatrix = remember { Matrix() }
    val bitmapPaint = remember {
        Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    }

    val currentOnZoom by rememberUpdatedState(onZoomChange)
    val currentOnOffsetX by rememberUpdatedState(onOffsetXChange)
    val currentOnOffsetY by rememberUpdatedState(onOffsetYChange)
    val currentOnGestureActive by rememberUpdatedState(onGestureActiveChange)
    val currentOnMatrixSnapshot by rememberUpdatedState(onMatrixSnapshotChange)

    fun publishSnapshot(snapshot: CropMatrixSnapshot) {
        currentOnZoom(snapshot.zoomMultiplier)
        currentOnOffsetX(snapshot.normalizedOffsetX)
        currentOnOffsetY(snapshot.normalizedOffsetY)
        currentOnMatrixSnapshot(snapshot)
    }

    val targetAspectRatio = aspectRatio.coerceIn(0.56f, 1.85f)
    val animatedAspectRatio by animateFloatAsState(
        targetValue = targetAspectRatio,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cropAspectRatioSpring"
    )

    val gridAlpha by animateFloatAsState(
        targetValue = if (controller.isGesturing) 0.85f else 0.40f,
        animationSpec = tween(160),
        label = "cropGridAlpha"
    )

    DisposableEffect(controller) {
        onDispose {
            controller.cancelAnimations()
            currentOnGestureActive(false)
        }
    }

    val displayZoom = controller.zoomMultiplier.coerceIn(1f, 5f)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Matrix-Driven Interactive Crop & Zoom Viewport
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .aspectRatio(
                    animatedAspectRatio,
                    matchHeightConstraintsFirst = animatedAspectRatio < 0.85f
                )
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black)
                .border(
                    width = if (controller.isGesturing) 2.dp else 1.5.dp,
                    color = colorScheme.primary.copy(alpha = if (controller.isGesturing) 0.95f else 0.72f),
                    shape = RoundedCornerShape(22.dp)
                )
                .clipToBounds()
                .testTag("crop_interactive_viewport"),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val viewportW = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
            val viewportH = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
            val srcW = rotatedBitmap.width.toFloat().coerceAtLeast(1f)
            val srcH = rotatedBitmap.height.toFloat().coerceAtLeast(1f)

            LaunchedEffect(rotatedBitmap, viewportW, viewportH) {
                controller.configureGeometry(
                    srcW = srcW,
                    srcH = srcH,
                    vpW = viewportW,
                    vpH = viewportH,
                    restoreZoom = zoom,
                    restoreNormX = offsetX,
                    restoreNormY = offsetY
                )
                currentOnMatrixSnapshot(controller.createClampedSnapshot())
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(controller, rotatedBitmap) {
                        detectTapGestures(
                            onDoubleTap = { tapOffset ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (controller.zoomMultiplier > 1.18f) {
                                    controller.animateToZoom(
                                        scope = scope,
                                        targetZoomMultiplier = 1f,
                                        centerImage = true,
                                        onSettled = { publishSnapshot(it) }
                                    )
                                } else {
                                    controller.animateToZoom(
                                        scope = scope,
                                        targetZoomMultiplier = 2.35f,
                                        focalPoint = tapOffset,
                                        centerImage = false,
                                        onSettled = { publishSnapshot(it) }
                                    )
                                }
                            }
                        )
                    }
                    .pointerInput(controller, rotatedBitmap) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            controller.beginGesture()
                            currentOnGestureActive(true)
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(firstDown.uptimeMillis, firstDown.position)
                            var hadMultiTouch = false
                            var movedSignificantly = false

                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedChanges = event.changes.filter { it.pressed }
                                    if (pressedChanges.isNotEmpty()) {
                                        if (pressedChanges.size > 1) {
                                            hadMultiTouch = true
                                            velocityTracker.resetTracking()
                                        }

                                        val gestureZoom = event.calculateZoom()
                                        val pan = event.calculatePan()
                                        val centroid = event.calculateCentroid(useCurrent = true)

                                        val zoomChanged = abs(gestureZoom - 1f) > 0.0005f
                                        val panChanged = pan != Offset.Zero

                                        if (zoomChanged || panChanged) {
                                            movedSignificantly = true
                                            controller.applyGesture(
                                                panDelta = pan,
                                                zoomFactor = gestureZoom,
                                                centroid = centroid
                                            )

                                            if (pressedChanges.size == 1 && !hadMultiTouch) {
                                                val single = pressedChanges.first()
                                                velocityTracker.addPosition(single.uptimeMillis, single.position)
                                            }

                                            // Keep live zoom pill & external draft state synchronized smoothly
                                            val liveSnapshot = controller.createClampedSnapshot()
                                            currentOnZoom(liveSnapshot.zoomMultiplier)
                                            currentOnOffsetX(liveSnapshot.normalizedOffsetX)
                                            currentOnOffsetY(liveSnapshot.normalizedOffsetY)

                                            event.changes.forEach { change ->
                                                if (change.positionChanged()) {
                                                    change.consume()
                                                }
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                val releaseVelocity = if (!hadMultiTouch && movedSignificantly) {
                                    val v = velocityTracker.calculateVelocity()
                                    Offset(v.x, v.y)
                                } else {
                                    Offset.Zero
                                }
                                currentOnGestureActive(false)
                                controller.endGestureWithSpring(
                                    scope = scope,
                                    velocityPxPerSec = releaseVelocity,
                                    onSettled = { settled -> publishSnapshot(settled) }
                                )
                            }
                        }
                    }
            ) {
                // Direct Matrix-Rendered Image + Rule-of-Thirds & Corner Crop Guides
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Read matrixVersion so Compose invalidates draw phase on every gesture/spring tick
                    @Suppress("UNUSED_VARIABLE")
                    val tick = controller.matrixVersion
                    controller.copyMatrixTo(renderMatrix)

                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawBitmap(rotatedBitmap, renderMatrix, bitmapPaint)
                    }

                    val w = size.width
                    val h = size.height
                    val gridColor = Color.White.copy(alpha = gridAlpha)

                    // Vertical thirds
                    drawLine(gridColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), strokeWidth = 1.dp.toPx())

                    // Horizontal thirds
                    drawLine(gridColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), strokeWidth = 1.dp.toPx())

                    // Crisp L-shaped corner crop brackets
                    val bracketLen = 22.dp.toPx()
                    val bracketStroke = 3.dp.toPx()
                    val inset = 2.dp.toPx()
                    val bracketColor = Color.White.copy(alpha = 0.94f)

                    drawLine(bracketColor, Offset(inset, inset), Offset(inset + bracketLen, inset), bracketStroke)
                    drawLine(bracketColor, Offset(inset, inset), Offset(inset, inset + bracketLen), bracketStroke)
                    drawLine(bracketColor, Offset(w - inset, inset), Offset(w - inset - bracketLen, inset), bracketStroke)
                    drawLine(bracketColor, Offset(w - inset, inset), Offset(w - inset, inset + bracketLen), bracketStroke)
                    drawLine(bracketColor, Offset(inset, h - inset), Offset(inset + bracketLen, h - inset), bracketStroke)
                    drawLine(bracketColor, Offset(inset, h - inset), Offset(inset, h - inset - bracketLen), bracketStroke)
                    drawLine(bracketColor, Offset(w - inset, h - inset), Offset(w - inset - bracketLen, h - inset), bracketStroke)
                    drawLine(bracketColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - bracketLen), bracketStroke)

                    if (showCircularGuide) {
                        val radius = minOf(w, h) * 0.46f
                        val maskPath = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(0f, 0f, w, h))
                            addOval(
                                Rect(
                                    left = w / 2f - radius,
                                    top = h / 2f - radius,
                                    right = w / 2f + radius,
                                    bottom = h / 2f + radius
                                )
                            )
                        }
                        drawPath(maskPath, color = Color.Black.copy(alpha = 0.54f))
                        drawCircle(
                            color = Color.White.copy(alpha = 0.88f),
                            radius = radius,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                // Live Zoom Pill Badge
                androidx.compose.animation.AnimatedVisibility(
                    visible = controller.isGesturing || displayZoom > 1.02f,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(220)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1fx", displayZoom),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Spring-Animated Zoom Controls, Rotate & Reset
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    controller.animateToZoom(
                        scope = scope,
                        targetZoomMultiplier = (displayZoom - 0.35f).coerceAtLeast(1f),
                        onSettled = { publishSnapshot(it) }
                    )
                },
                enabled = displayZoom > 1.01f,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceVariant)
                    .testTag("crop_zoom_out_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Zoom Out",
                    tint = if (displayZoom > 1.01f) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp)
                )
            }

            Slider(
                value = displayZoom,
                onValueChange = { nextZoom ->
                    val snapshot = controller.setZoomImmediate(nextZoom)
                    publishSnapshot(snapshot)
                },
                valueRange = 1f..5f,
                colors = SliderDefaults.colors(
                    thumbColor = colorScheme.primary,
                    activeTrackColor = colorScheme.primary,
                    inactiveTrackColor = colorScheme.outline.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("crop_zoom_slider")
            )

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    controller.animateToZoom(
                        scope = scope,
                        targetZoomMultiplier = (displayZoom + 0.35f).coerceAtMost(5f),
                        onSettled = { publishSnapshot(it) }
                    )
                },
                enabled = displayZoom < 4.99f,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceVariant)
                    .testTag("crop_zoom_in_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Zoom In",
                    tint = if (displayZoom < 4.99f) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp)
                )
            }

            if (onRotationChange != null) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.cancelAnimations()
                        onRotationChange((rotationDegrees + 90f) % 360f)
                        onZoomChange(1f)
                        onOffsetXChange(0f)
                        onOffsetYChange(0f)
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surfaceVariant)
                        .testTag("crop_rotate_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                        contentDescription = "Rotate 90 degrees",
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (rotationDegrees % 360f != 0f) {
                        onRotationChange?.invoke(0f)
                    }
                    controller.animateToZoom(
                        scope = scope,
                        targetZoomMultiplier = 1f,
                        centerImage = true,
                        onSettled = { publishSnapshot(it) }
                    )
                },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceVariant)
                    .testTag("crop_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset Crop",
                    tint = colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Pinch or double-tap to zoom • Drag to frame",
            color = colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Full 1:1 Square Profile Picture Cropping Modal backed by [CropMatrixController]
 * with zero-allocation Matrix Circular Preview and deterministic 512x512 output export.
 */
@Composable
fun ProfilePictureCropDialog(
    sourceBitmap: Bitmap,
    onDismiss: () -> Unit,
    onSaveCroppedBase64: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var rotationDegrees by remember { mutableFloatStateOf(0f) }
    var latestMatrixSnapshot by remember { mutableStateOf<CropMatrixSnapshot?>(null) }
    var isSavingCrop by remember { mutableStateOf(false) }

    val rotatedBitmap = remember(sourceBitmap, rotationDegrees) {
        if (rotationDegrees % 360f == 0f) sourceBitmap
        else ImageUtils.rotateBitmap(sourceBitmap, rotationDegrees)
    }
    val previewMatrix = remember { Matrix() }
    val previewPaint = remember {
        Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    }

    Dialog(
        onDismissRequest = { if (!isSavingCrop) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .widthIn(max = 480.dp)
                .border(1.dp, colorScheme.outline, RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Crop Profile Photo",
                        style = MaterialTheme.typography.titleLarge,
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { if (!isSavingCrop) onDismiss() }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel",
                            tint = colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                InteractiveImageCropEditor(
                    sourceBitmap = sourceBitmap,
                    aspectRatio = 1f,
                    zoom = zoom,
                    onZoomChange = { zoom = it },
                    offsetX = offsetX,
                    onOffsetXChange = { offsetX = it },
                    offsetY = offsetY,
                    onOffsetYChange = { offsetY = it },
                    rotationDegrees = rotationDegrees,
                    onRotationChange = { rotationDegrees = it },
                    showCircularGuide = true,
                    onMatrixSnapshotChange = { latestMatrixSnapshot = it }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Zero-allocation Matrix-Driven Live Circular Avatar Preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colorScheme.surfaceVariant)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.Black)
                            .border(2.dp, colorScheme.primary, CircleShape)
                            .clipToBounds()
                    ) {
                        val boxW = size.width.coerceAtLeast(1f)
                        val boxH = size.height.coerceAtLeast(1f)
                        val snap = latestMatrixSnapshot
                        previewMatrix.reset()
                        if (snap != null && snap.matrixValues.size == 9 && snap.viewportWidth > 1f && snap.viewportHeight > 1f) {
                            previewMatrix.setValues(snap.toFloatArray())
                            previewMatrix.postScale(boxW / snap.viewportWidth, boxH / snap.viewportHeight)
                        } else {
                            val srcW = rotatedBitmap.width.toFloat().coerceAtLeast(1f)
                            val srcH = rotatedBitmap.height.toFloat().coerceAtLeast(1f)
                            val baseScale = maxOf(boxW / srcW, boxH / srcH) * zoom.coerceIn(1f, 5f)
                            val dispW = srcW * baseScale
                            val dispH = srcH * baseScale
                            val maxShiftX = maxOf(0f, (dispW - boxW) / 2f)
                            val maxShiftY = maxOf(0f, (dispH - boxH) / 2f)
                            previewMatrix.setScale(baseScale, baseScale)
                            previewMatrix.postTranslate(
                                (boxW - dispW) / 2f + offsetX * maxShiftX,
                                (boxH - dispH) / 2f + offsetY * maxShiftY
                            )
                        }
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawBitmap(rotatedBitmap, previewMatrix, previewPaint)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Live Profile Preview",
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSavingCrop,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("crop_cancel_button")
                    ) {
                        Text(
                            text = "Cancel",
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = {
                            if (isSavingCrop) return@Button
                            isSavingCrop = true
                            val snapshot = latestMatrixSnapshot
                            scope.launch {
                                val base64 = withContext(Dispatchers.Default) {
                                    val cropped = if (snapshot != null) {
                                        ImageUtils.cropBitmapWithMatrix(
                                            source = sourceBitmap,
                                            matrixValues = snapshot.toFloatArray(),
                                            viewportWidth = snapshot.viewportWidth,
                                            viewportHeight = snapshot.viewportHeight,
                                            aspectRatio = 1f,
                                            outputMaxDimension = 512,
                                            rotationDegrees = rotationDegrees
                                        )
                                    } else {
                                        ImageUtils.cropAndScaleBitmap(
                                            source = sourceBitmap,
                                            zoom = zoom,
                                            offsetXNormalized = offsetX,
                                            offsetYNormalized = offsetY,
                                            aspectRatio = 1f,
                                            outputMaxDimension = 512,
                                            rotationDegrees = rotationDegrees
                                        )
                                    }
                                    ImageUtils.bitmapToCompressedBase64(
                                        bitmap = cropped,
                                        maxDimension = 512,
                                        quality = 86
                                    )
                                }
                                isSavingCrop = false
                                onSaveCroppedBase64(base64)
                            }
                        },
                        enabled = !isSavingCrop,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("crop_save_button")
                    ) {
                        if (isSavingCrop) {
                            CircularProgressIndicator(
                                color = colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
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
        }
    }
}
