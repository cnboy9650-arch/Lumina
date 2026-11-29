package com.example.ui

import android.graphics.Matrix
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Immutable snapshot of the 2D affine transformation matrix and viewport dimensions
 * used to export a pixel-exact cropped bitmap matching the interactive preview 1:1.
 */
@Immutable
data class CropMatrixSnapshot(
    val matrixValues: List<Float>,
    val viewportWidth: Float,
    val viewportHeight: Float,
    val zoomMultiplier: Float,
    val normalizedOffsetX: Float,
    val normalizedOffsetY: Float
) {
    fun toFloatArray(): FloatArray = matrixValues.toFloatArray()
}

/**
 * Dedicated 2D affine transformation matrix controller with spring-based physics animations.
 *
 * Maps coordinates directly from rotated source bitmap pixel space (0..srcW, 0..srcH)
 * into viewport pixel space (0..viewportW, 0..viewportH) using [android.graphics.Matrix]:
 *   x' = scale * x + tx
 *   y' = scale * y + ty
 *
 * Supports:
 * - Focal-point multi-touch pinch-to-zoom and 1-finger pan via affine matrix post-multiplication
 * - Tactile rubber-band elastic overscroll & over-zoom resistance while fingers are down
 * - Spring-physics momentum fling and elastic edge snap-back on gesture release
 * - Smooth spring transitions for double-tap zoom, slider/button zoom, and reset
 * - 1:1 parity with [com.example.data.ImageUtils.cropBitmapWithMatrix]
 */
@Stable
class CropMatrixController(
    val minZoomMultiplier: Float = 1f,
    val maxZoomMultiplier: Float = 5f
) {
    private val internalMatrix = Matrix()
    private val scratchValues = FloatArray(9)

    // Observable transform parameters driving draw-phase invalidation without layout passes
    var scale by mutableFloatStateOf(1f)
        private set
    var translateX by mutableFloatStateOf(0f)
        private set
    var translateY by mutableFloatStateOf(0f)
        private set

    // Monotonic version counter to notify Compose Canvas draw blocks
    var matrixVersion by mutableIntStateOf(0)
        private set

    var sourceWidth by mutableFloatStateOf(1f)
        private set
    var sourceHeight by mutableFloatStateOf(1f)
        private set
    var viewportWidth by mutableFloatStateOf(1f)
        private set
    var viewportHeight by mutableFloatStateOf(1f)
        private set

    var isGesturing by mutableStateOf(false)
        private set

    private var activeAnimationJob: Job? = null

    /** Base scale at which the source bitmap completely fills the viewport with zero black bars. */
    val baseFillScale: Float
        get() {
            if (sourceWidth <= 0f || sourceHeight <= 0f || viewportWidth <= 0f || viewportHeight <= 0f) {
                return 1f
            }
            return max(viewportWidth / sourceWidth, viewportHeight / sourceHeight)
        }

    val minScale: Float
        get() = baseFillScale * minZoomMultiplier

    val maxScale: Float
        get() = baseFillScale * maxZoomMultiplier

    /** Relative zoom level in [1f..5f] (may momentarily stretch during elastic pinch). */
    val zoomMultiplier: Float
        get() {
            val base = baseFillScale.coerceAtLeast(0.0001f)
            return scale / base
        }

    /** Normalized pan X in [-1f..1f] where +1 reveals the left edge and -1 reveals the right edge. */
    val normalizedOffsetX: Float
        get() {
            val dispW = sourceWidth * scale
            val maxShift = max(0f, (dispW - viewportWidth) / 2f)
            if (maxShift <= 0.5f) return 0f
            val centeredTx = (viewportWidth - dispW) / 2f
            return ((translateX - centeredTx) / maxShift).coerceIn(-1f, 1f)
        }

    /** Normalized pan Y in [-1f..1f] where +1 reveals the top edge and -1 reveals the bottom edge. */
    val normalizedOffsetY: Float
        get() {
            val dispH = sourceHeight * scale
            val maxShift = max(0f, (dispH - viewportHeight) / 2f)
            if (maxShift <= 0.5f) return 0f
            val centeredTy = (viewportHeight - dispH) / 2f
            return ((translateY - centeredTy) / maxShift).coerceIn(-1f, 1f)
        }

    /** Copies the current affine transform into [outMatrix] for Canvas rendering or export. */
    fun copyMatrixTo(outMatrix: Matrix) {
        outMatrix.set(internalMatrix)
    }

    /**
     * Produces a strictly clamped, immutable [CropMatrixSnapshot] guaranteed to have zero black borders.
     */
    fun createClampedSnapshot(): CropMatrixSnapshot {
        val clamped = clampTransform(scale, translateX, translateY)
        val exportMatrix = Matrix().apply {
            setScale(clamped.scale, clamped.scale)
            postTranslate(clamped.tx, clamped.ty)
        }
        val values = FloatArray(9)
        exportMatrix.getValues(values)

        val base = baseFillScale.coerceAtLeast(0.0001f)
        val clampedZoom = (clamped.scale / base).coerceIn(minZoomMultiplier, maxZoomMultiplier)
        val dispW = sourceWidth * clamped.scale
        val dispH = sourceHeight * clamped.scale
        val maxShiftX = max(0f, (dispW - viewportWidth) / 2f)
        val maxShiftY = max(0f, (dispH - viewportHeight) / 2f)
        val normX = if (maxShiftX > 0.5f) {
            ((clamped.tx - (viewportWidth - dispW) / 2f) / maxShiftX).coerceIn(-1f, 1f)
        } else {
            0f
        }
        val normY = if (maxShiftY > 0.5f) {
            ((clamped.ty - (viewportHeight - dispH) / 2f) / maxShiftY).coerceIn(-1f, 1f)
        } else {
            0f
        }

        return CropMatrixSnapshot(
            matrixValues = values.toList(),
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
            zoomMultiplier = clampedZoom,
            normalizedOffsetX = normX,
            normalizedOffsetY = normY
        )
    }

    /**
     * Updates geometry when the source bitmap, rotation, or viewport aspect ratio changes.
     * Restores the requested normalized zoom & pan cleanly inside the new geometry bounds.
     */
    fun configureGeometry(
        srcW: Float,
        srcH: Float,
        vpW: Float,
        vpH: Float,
        restoreZoom: Float = 1f,
        restoreNormX: Float = 0f,
        restoreNormY: Float = 0f
    ) {
        val safeSrcW = srcW.coerceAtLeast(1f)
        val safeSrcH = srcH.coerceAtLeast(1f)
        val safeVpW = vpW.coerceAtLeast(1f)
        val safeVpH = vpH.coerceAtLeast(1f)

        val geometryChanged = abs(safeSrcW - sourceWidth) > 0.5f ||
            abs(safeSrcH - sourceHeight) > 0.5f ||
            abs(safeVpW - viewportWidth) > 0.5f ||
            abs(safeVpH - viewportHeight) > 0.5f

        sourceWidth = safeSrcW
        sourceHeight = safeSrcH
        viewportWidth = safeVpW
        viewportHeight = safeVpH

        if (geometryChanged || matrixVersion == 0) {
            cancelAnimations()
            val clampedZoom = restoreZoom.coerceIn(minZoomMultiplier, maxZoomMultiplier)
            val targetScale = baseFillScale * clampedZoom
            val dispW = safeSrcW * targetScale
            val dispH = safeSrcH * targetScale
            val maxShiftX = max(0f, (dispW - safeVpW) / 2f)
            val maxShiftY = max(0f, (dispH - safeVpH) / 2f)
            val targetTx = (safeVpW - dispW) / 2f + restoreNormX.coerceIn(-1f, 1f) * maxShiftX
            val targetTy = (safeVpH - dispH) / 2f + restoreNormY.coerceIn(-1f, 1f) * maxShiftY
            setMatrixDirect(targetScale, targetTx, targetTy)
        }
    }

    fun beginGesture() {
        cancelAnimations()
        isGesturing = true
    }

    /**
     * Applies a multi-touch pinch and/or pan gesture directly onto the 2D affine [Matrix]
     * with tactile rubber-band resistance beyond the natural scale/translation edges.
     */
    fun applyGesture(
        panDelta: Offset,
        zoomFactor: Float,
        centroid: Offset
    ) {
        if (viewportWidth <= 1f || viewportHeight <= 1f) return

        val pivotX = if (centroid != Offset.Unspecified) centroid.x else viewportWidth / 2f
        val pivotY = if (centroid != Offset.Unspecified) centroid.y else viewportHeight / 2f

        // Compute damped elastic scale so pinching slightly past 1x or 5x feels cushioned
        val minElasticScale = minScale * 0.84f
        val maxElasticScale = maxScale * 1.15f
        val rawNextScale = scale * zoomFactor
        val effectiveNextScale = when {
            rawNextScale < minScale -> {
                val under = minScale - rawNextScale
                val dampedUnder = under * 0.35f
                (minScale - dampedUnder).coerceAtLeast(minElasticScale)
            }
            rawNextScale > maxScale -> {
                val over = rawNextScale - maxScale
                val dampedOver = over * 0.35f
                (maxScale + dampedOver).coerceAtMost(maxElasticScale)
            }
            else -> rawNextScale
        }

        val effectiveZoomRatio = if (scale > 0.0001f) effectiveNextScale / scale else 1f

        // Apply exact affine scale around pinch centroid
        val working = Matrix(internalMatrix)
        if (abs(effectiveZoomRatio - 1f) > 0.0001f) {
            working.postScale(effectiveZoomRatio, effectiveZoomRatio, pivotX, pivotY)
        }

        // Compute damped elastic pan when dragging past viewport boundaries
        working.getValues(scratchValues)
        val postScaleVal = scratchValues[Matrix.MSCALE_X]
        val postTx = scratchValues[Matrix.MTRANS_X]
        val postTy = scratchValues[Matrix.MTRANS_Y]

        val bounds = translationBoundsFor(postScaleVal)
        val dampedPanX = dampPanDelta(postTx, panDelta.x, bounds.minTx, bounds.maxTx)
        val dampedPanY = dampPanDelta(postTy, panDelta.y, bounds.minTy, bounds.maxTy)

        working.postTranslate(dampedPanX, dampedPanY)
        working.getValues(scratchValues)

        // Cap absolute elastic overscroll to keep image comfortably visible
        val maxOverscrollX = viewportWidth * 0.18f
        val maxOverscrollY = viewportHeight * 0.18f
        val finalTx = scratchValues[Matrix.MTRANS_X].coerceIn(
            bounds.minTx - maxOverscrollX,
            bounds.maxTx + maxOverscrollX
        )
        val finalTy = scratchValues[Matrix.MTRANS_Y].coerceIn(
            bounds.minTy - maxOverscrollY,
            bounds.maxTy + maxOverscrollY
        )

        setMatrixDirect(postScaleVal, finalTx, finalTy)
    }

    /**
     * Ends an active finger gesture and triggers smooth spring-based physics settling:
     * - Projects gentle fling momentum along pan velocity when within bounds
     * - Bounces elastically back to exact edge & zoom boundaries when over-stretched
     */
    fun endGestureWithSpring(
        scope: CoroutineScope,
        velocityPxPerSec: Offset = Offset.Zero,
        onSettled: (CropMatrixSnapshot) -> Unit = {}
    ) {
        isGesturing = false
        cancelAnimations()

        val startScale = scale
        val startTx = translateX
        val startTy = translateY

        val isOverOrUnderZoomed = startScale < minScale - 0.0005f || startScale > maxScale + 0.0005f
        val currentBounds = translationBoundsFor(startScale.coerceIn(minScale, maxScale))
        val isOutOfBounds = startTx < currentBounds.minTx - 0.5f ||
            startTx > currentBounds.maxTx + 0.5f ||
            startTy < currentBounds.minTy - 0.5f ||
            startTy > currentBounds.maxTy + 0.5f

        // Project natural fling coast distance (~140ms inertial decay) when releasing inside bounds
        val flingFactor = if (isOverOrUnderZoomed || isOutOfBounds) 0.03f else 0.14f
        val projectedTx = startTx + (velocityPxPerSec.x * flingFactor).coerceIn(-viewportWidth * 0.45f, viewportWidth * 0.45f)
        val projectedTy = startTy + (velocityPxPerSec.y * flingFactor).coerceIn(-viewportHeight * 0.45f, viewportHeight * 0.45f)

        // When snapping back from elastic zoom, preserve the viewport center focal anchor
        val targetScale = startScale.coerceIn(minScale, maxScale)
        val anchoredTx = if (abs(targetScale - startScale) > 0.0001f && startScale > 0.0001f) {
            val cx = viewportWidth / 2f
            cx + (projectedTx - cx) * (targetScale / startScale)
        } else {
            projectedTx
        }
        val anchoredTy = if (abs(targetScale - startScale) > 0.0001f && startScale > 0.0001f) {
            val cy = viewportHeight / 2f
            cy + (projectedTy - cy) * (targetScale / startScale)
        } else {
            projectedTy
        }

        val clampedTarget = clampTransform(targetScale, anchoredTx, anchoredTy)

        val needsAnimation = abs(clampedTarget.scale - startScale) > 0.0005f ||
            abs(clampedTarget.tx - startTx) > 0.5f ||
            abs(clampedTarget.ty - startTy) > 0.5f

        if (!needsAnimation) {
            setMatrixDirect(clampedTarget.scale, clampedTarget.tx, clampedTarget.ty)
            onSettled(createClampedSnapshot())
            return
        }

        val damping = if (isOverOrUnderZoomed || isOutOfBounds) {
            Spring.DampingRatioLowBouncy
        } else {
            Spring.DampingRatioNoBouncy
        }
        val stiffness = if (isOverOrUnderZoomed || isOutOfBounds) {
            Spring.StiffnessMediumLow
        } else {
            Spring.StiffnessLow
        }

        activeAnimationJob = scope.launch {
            val scaleAnim = Animatable(startScale)
            val txAnim = Animatable(startTx)
            val tyAnim = Animatable(startTy)

            val spec = spring<Float>(dampingRatio = damping, stiffness = stiffness)

            val j1 = launch {
                scaleAnim.animateTo(clampedTarget.scale, animationSpec = spec) {
                    setMatrixDirect(value, txAnim.value, tyAnim.value)
                }
            }
            val j2 = launch {
                txAnim.animateTo(
                    targetValue = clampedTarget.tx,
                    animationSpec = spec,
                    initialVelocity = if (isOutOfBounds) 0f else velocityPxPerSec.x * 0.35f
                ) {
                    setMatrixDirect(scaleAnim.value, value, tyAnim.value)
                }
            }
            val j3 = launch {
                tyAnim.animateTo(
                    targetValue = clampedTarget.ty,
                    animationSpec = spec,
                    initialVelocity = if (isOutOfBounds) 0f else velocityPxPerSec.y * 0.35f
                ) {
                    setMatrixDirect(scaleAnim.value, txAnim.value, value)
                }
            }
            j1.join()
            j2.join()
            j3.join()

            setMatrixDirect(clampedTarget.scale, clampedTarget.tx, clampedTarget.ty)
            onSettled(createClampedSnapshot())
        }
    }

    /**
     * Directly applies a zoom multiplier from the continuous Zoom Slider while keeping the
     * viewport center focal point rock-steady and strictly within crop bounds.
     */
    fun setZoomImmediate(
        targetZoomMultiplier: Float,
        focalPoint: Offset = Offset(viewportWidth / 2f, viewportHeight / 2f)
    ): CropMatrixSnapshot {
        cancelAnimations()
        val safeTargetScale = (baseFillScale * targetZoomMultiplier.coerceIn(minZoomMultiplier, maxZoomMultiplier))
            .coerceIn(minScale, maxScale)
        val ratio = if (scale > 0.0001f) safeTargetScale / scale else 1f
        val rawTx = focalPoint.x + (translateX - focalPoint.x) * ratio
        val rawTy = focalPoint.y + (translateY - focalPoint.y) * ratio
        val clamped = clampTransform(safeTargetScale, rawTx, rawTy)
        setMatrixDirect(clamped.scale, clamped.tx, clamped.ty)
        return createClampedSnapshot()
    }

    /**
     * Smoothly animates to [targetZoomMultiplier] around [focalPoint] using spring physics
     * (used for double-tap zoom, +/- step buttons, and reset).
     */
    fun animateToZoom(
        scope: CoroutineScope,
        targetZoomMultiplier: Float,
        focalPoint: Offset = Offset(viewportWidth / 2f, viewportHeight / 2f),
        centerImage: Boolean = false,
        onSettled: (CropMatrixSnapshot) -> Unit = {}
    ) {
        cancelAnimations()
        val startScale = scale
        val startTx = translateX
        val startTy = translateY

        val targetScale = (baseFillScale * targetZoomMultiplier.coerceIn(minZoomMultiplier, maxZoomMultiplier))
            .coerceIn(minScale, maxScale)

        val desiredTx: Float
        val desiredTy: Float
        if (centerImage) {
            desiredTx = (viewportWidth - sourceWidth * targetScale) / 2f
            desiredTy = (viewportHeight - sourceHeight * targetScale) / 2f
        } else {
            val ratio = if (startScale > 0.0001f) targetScale / startScale else 1f
            desiredTx = focalPoint.x + (startTx - focalPoint.x) * ratio
            desiredTy = focalPoint.y + (startTy - focalPoint.y) * ratio
        }
        val clamped = clampTransform(targetScale, desiredTx, desiredTy)

        activeAnimationJob = scope.launch {
            val progress = Animatable(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) {
                val t = value
                val curScale = startScale + (clamped.scale - startScale) * t
                val curTx = startTx + (clamped.tx - startTx) * t
                val curTy = startTy + (clamped.ty - startTy) * t
                setMatrixDirect(curScale, curTx, curTy)
            }
            setMatrixDirect(clamped.scale, clamped.tx, clamped.ty)
            onSettled(createClampedSnapshot())
        }
    }

    fun cancelAnimations() {
        activeAnimationJob?.cancel()
        activeAnimationJob = null
    }

    internal data class TransformParams(val scale: Float, val tx: Float, val ty: Float)
    internal data class TranslationBounds(val minTx: Float, val maxTx: Float, val minTy: Float, val maxTy: Float)

    internal fun translationBoundsFor(targetScale: Float): TranslationBounds {
        val dispW = sourceWidth * targetScale
        val dispH = sourceHeight * targetScale
        val minTx: Float
        val maxTx: Float
        if (dispW <= viewportWidth) {
            val centered = (viewportWidth - dispW) / 2f
            minTx = centered
            maxTx = centered
        } else {
            minTx = viewportWidth - dispW
            maxTx = 0f
        }

        val minTy: Float
        val maxTy: Float
        if (dispH <= viewportHeight) {
            val centered = (viewportHeight - dispH) / 2f
            minTy = centered
            maxTy = centered
        } else {
            minTy = viewportHeight - dispH
            maxTy = 0f
        }
        return TranslationBounds(minTx, maxTx, minTy, maxTy)
    }

    internal fun clampTransform(rawScale: Float, rawTx: Float, rawTy: Float): TransformParams {
        val clampedScale = rawScale.coerceIn(minScale, maxScale)
        val bounds = translationBoundsFor(clampedScale)
        return TransformParams(
            scale = clampedScale,
            tx = rawTx.coerceIn(bounds.minTx, bounds.maxTx),
            ty = rawTy.coerceIn(bounds.minTy, bounds.maxTy)
        )
    }

    private fun dampPanDelta(current: Float, delta: Float, minBound: Float, maxBound: Float): Float {
        val pullingPastMin = current < minBound && delta < 0f
        val pullingPastMax = current > maxBound && delta > 0f
        if (!pullingPastMin && !pullingPastMax) return delta
        val overshoot = if (pullingPastMin) (minBound - current) else (current - maxBound)
        val resistance = 1f / (1f + overshoot / 140f)
        return delta * resistance * 0.45f
    }

    private fun setMatrixDirect(nextScale: Float, nextTx: Float, nextTy: Float) {
        scale = nextScale
        translateX = nextTx
        translateY = nextTy
        internalMatrix.reset()
        internalMatrix.setScale(nextScale, nextScale)
        internalMatrix.postTranslate(nextTx, nextTy)
        matrixVersion++
    }
}
