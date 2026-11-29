package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageUtils {

    /**
     * Creates a temporary FileProvider URI inside cacheDir/camera_photos for
     * camera capture via TakePicture or CameraX ImageCapture.
     */
    fun createCameraTempUri(context: Context): Uri {
        val file = createCameraTempFile(context)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun createCameraTempFile(context: Context): File {
        val dir = File(context.cacheDir, "camera_photos")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return File(dir, "lumina_cam_${System.currentTimeMillis()}.jpg")
    }

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        val normalized = ((degrees % 360f) + 360f) % 360f
        if (normalized == 0f) return source
        val matrix = Matrix().apply { postRotate(normalized) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun transformCapturedBitmap(
        source: Bitmap,
        rotationDegrees: Float = 0f,
        mirrorHorizontally: Boolean = false
    ): Bitmap {
        val normalized = ((rotationDegrees % 360f) + 360f) % 360f
        if (normalized == 0f && !mirrorHorizontally) return source
        val matrix = Matrix().apply {
            if (normalized != 0f) postRotate(normalized)
            if (mirrorHorizontally) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    /**
     * Decodes a gallery or camera URI with automatic EXIF orientation handling (ImageDecoder on API 28+)
     * while preserving crisp high-resolution detail up to [maxDimension].
     */
    suspend fun loadBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 2048
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val srcW = info.size.width.coerceAtLeast(1)
                    val srcH = info.size.height.coerceAtLeast(1)
                    if (srcW > maxDimension || srcH > maxDimension) {
                        val scale = min(maxDimension.toFloat() / srcW, maxDimension.toFloat() / srcH)
                        val targetW = (srcW * scale).roundToInt().coerceAtLeast(1)
                        val targetH = (srcH * scale).roundToInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
            } else {
                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOptions)
                }
                val rawW = boundsOptions.outWidth.coerceAtLeast(1)
                val rawH = boundsOptions.outHeight.coerceAtLeast(1)
                var sampleSize = 1
                while ((rawW / sampleSize) > maxDimension * 2 || (rawH / sampleSize) > maxDimension * 2) {
                    sampleSize *= 2
                }
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return@withContext null

                val width = decoded.width
                val height = decoded.height
                if (width > maxDimension || height > maxDimension) {
                    val scale = min(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
                    val targetW = (width * scale).roundToInt().coerceAtLeast(1)
                    val targetH = (height * scale).roundToInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
                } else {
                    decoded
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadBitmapFromFile(
        file: File,
        maxDimension: Int = 2048
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (!file.exists()) return@withContext null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val srcW = info.size.width.coerceAtLeast(1)
                    val srcH = info.size.height.coerceAtLeast(1)
                    if (srcW > maxDimension || srcH > maxDimension) {
                        val scale = min(maxDimension.toFloat() / srcW, maxDimension.toFloat() / srcH)
                        decoder.setTargetSize(
                            (srcW * scale).roundToInt().coerceAtLeast(1),
                            (srcH * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return@withContext null
                val width = decoded.width
                val height = decoded.height
                if (width > maxDimension || height > maxDimension) {
                    val scale = min(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
                    Bitmap.createScaledBitmap(
                        decoded,
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    decoded
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun uriToCompressedBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        quality: Int = 80
    ): String? = withContext(Dispatchers.IO) {
        val bmp = loadBitmapFromUri(context, uri, maxDimension) ?: return@withContext null
        bitmapToCompressedBase64(bmp, maxDimension, quality)
    }

    /**
     * Computes consistent, deterministic, even-aligned output pixel dimensions for a given
     * [aspectRatio] and [outputMaxDimension] so cropped photos always match target geometry
     * identically across devices and screen densities.
     */
    fun computeConsistentOutputSize(
        aspectRatio: Float,
        outputMaxDimension: Int = 1440
    ): Pair<Int, Int> {
        val safeRatio = aspectRatio.coerceIn(0.45f, 2.2f)
        val safeMax = outputMaxDimension.coerceIn(64, 2048)
        val rawW: Int
        val rawH: Int
        if (safeRatio >= 1f) {
            rawW = safeMax
            rawH = (safeMax / safeRatio).roundToInt().coerceAtLeast(2)
        } else {
            rawH = safeMax
            rawW = (safeMax * safeRatio).roundToInt().coerceAtLeast(2)
        }
        // Align to even pixel dimensions for clean JPEG MCU / media codec compatibility
        val evenW = (rawW and 1.inv()).coerceAtLeast(2)
        val evenH = (rawH and 1.inv()).coerceAtLeast(2)
        return evenW to evenH
    }

    /**
     * Crops and renders [source] using the exact 2D affine [matrixValues] from [com.example.ui.CropMatrixController].
     * Maps the viewport rectangle [0..viewportWidth, 0..viewportHeight] 1-to-1 onto deterministic
     * output dimensions computed by [computeConsistentOutputSize].
     */
    fun cropBitmapWithMatrix(
        source: Bitmap,
        matrixValues: FloatArray,
        viewportWidth: Float,
        viewportHeight: Float,
        aspectRatio: Float = 1f,
        outputMaxDimension: Int = 1440,
        rotationDegrees: Float = 0f
    ): Bitmap {
        val workingSource = if (rotationDegrees % 360f != 0f) {
            rotateBitmap(source, rotationDegrees)
        } else {
            source
        }

        val (outW, outH) = computeConsistentOutputSize(
            aspectRatio = aspectRatio,
            outputMaxDimension = outputMaxDimension
        )

        val safeVpW = viewportWidth.coerceAtLeast(1f)
        val safeVpH = viewportHeight.coerceAtLeast(1f)
        val exportMatrix = Matrix().apply {
            if (matrixValues.size == 9) {
                setValues(matrixValues)
            } else {
                val baseScale = max(safeVpW / workingSource.width, safeVpH / workingSource.height)
                setScale(baseScale, baseScale)
                postTranslate(
                    (safeVpW - workingSource.width * baseScale) / 2f,
                    (safeVpH - workingSource.height * baseScale) / 2f
                )
            }
            postScale(outW.toFloat() / safeVpW, outH.toFloat() / safeVpH)
        }

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(workingSource, exportMatrix, paint)
        return output
    }

    /**
     * Exact 1:1 visual-to-bitmap cropper matching the finger crop viewport pixel-for-pixel
     * with deterministic, consistent output dimensions via [computeConsistentOutputSize]:
     * - [zoom]: 1.0f..5.0f scale relative to the base "fill-crop" size
     * - [offsetXNormalized], [offsetYNormalized]: -1.0f..1.0f pan where +1 means image moved right/down
     * - [aspectRatio]: target crop box width / height (1:1, 4:5, 9:16, 16:9)
     * - [rotationDegrees]: 0, 90, 180, 270
     */
    fun cropAndScaleBitmap(
        source: Bitmap,
        zoom: Float,
        offsetXNormalized: Float,
        offsetYNormalized: Float,
        aspectRatio: Float = 1f,
        outputMaxDimension: Int = 1440,
        rotationDegrees: Float = 0f
    ): Bitmap {
        val workingSource = if (rotationDegrees % 360f != 0f) {
            rotateBitmap(source, rotationDegrees)
        } else {
            source
        }

        val (outW, outH) = computeConsistentOutputSize(
            aspectRatio = aspectRatio,
            outputMaxDimension = outputMaxDimension
        )

        val safeZoom = zoom.coerceIn(1f, 5f)
        val srcW = workingSource.width.toFloat().coerceAtLeast(1f)
        val srcH = workingSource.height.toFloat().coerceAtLeast(1f)
        val baseFillScale = max(outW.toFloat() / srcW, outH.toFloat() / srcH)
        val finalScale = baseFillScale * safeZoom

        val dispW = srcW * finalScale
        val dispH = srcH * finalScale
        val maxShiftX = max(0f, (dispW - outW) / 2f)
        val maxShiftY = max(0f, (dispH - outH) / 2f)

        val tx = (outW - dispW) / 2f + offsetXNormalized.coerceIn(-1f, 1f) * maxShiftX
        val ty = (outH - dispH) / 2f + offsetYNormalized.coerceIn(-1f, 1f) * maxShiftY

        val matrix = Matrix().apply {
            setScale(finalScale, finalScale)
            postTranslate(tx, ty)
        }

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(workingSource, matrix, paint)
        return output
    }

    fun bitmapToJpegBytes(
        bitmap: Bitmap,
        maxDimension: Int = 2048,
        quality: Int = 95
    ): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val scale = if (width > maxDimension || height > maxDimension) {
            min(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        } else {
            1f
        }
        val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        } else {
            bitmap
        }

        val outputStream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 100), outputStream)
        return outputStream.toByteArray()
    }

    fun bitmapToCompressedBase64(
        bitmap: Bitmap,
        maxDimension: Int = 720,
        quality: Int = 80
    ): String {
        val bytes = bitmapToJpegBytes(bitmap, maxDimension, quality)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    /**
     * Preserves the highest possible visual fidelity within [maxBase64Chars].
     * Starts at high resolution (up to 1600px) and JPEG quality 95, stepping down gently
     * only if needed so Firestore document writes never exceed size limits while keeping photos razor-sharp.
     */
    fun bitmapToBestQualityBase64(
        bitmap: Bitmap,
        maxBase64Chars: Int = 720_000
    ): String {
        val safeCap = maxBase64Chars.coerceAtLeast(60_000)
        val attempts = listOf(
            1600 to 95,
            1600 to 90,
            1440 to 88,
            1360 to 85,
            1280 to 84,
            1200 to 80,
            1080 to 78,
            960 to 76,
            840 to 72,
            720 to 68,
            600 to 64
        )
        var lastEncoded = ""
        for ((dim, quality) in attempts) {
            val encoded = bitmapToCompressedBase64(bitmap, maxDimension = dim, quality = quality)
            lastEncoded = encoded
            if (encoded.length <= safeCap) {
                return encoded
            }
        }
        return lastEncoded
    }

    /**
     * Encodes existing original JPEG bytes directly to Base64 with ZERO recompression when they
     * already fit within [maxBase64Chars]; otherwise decodes and applies [bitmapToBestQualityBase64].
     */
    fun jpegBytesToBestQualityBase64(
        jpegBytes: ByteArray,
        maxBase64Chars: Int = 720_000
    ): String {
        if (jpegBytes.isEmpty()) return ""
        val safeCap = maxBase64Chars.coerceAtLeast(60_000)
        // Base64 size is ceil(bytes / 3) * 4; check before allocating if original fits verbatim
        val estimatedBase64Chars = ((jpegBytes.size + 2) / 3) * 4
        if (estimatedBase64Chars <= safeCap) {
            val direct = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
            if (direct.length <= safeCap) {
                return direct
            }
        }
        val decoded = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
            ?: return ""
        return bitmapToBestQualityBase64(decoded, maxBase64Chars = safeCap)
    }

    private val imageBitmapCache: LruCache<String, ImageBitmap> by lazy {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxKb / 6).coerceIn(8 * 1024, 36 * 1024)
        object : LruCache<String, ImageBitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, value: ImageBitmap): Int {
                val bytes = value.width.toLong() * value.height.toLong() * 4L
                return (bytes / 1024L).toInt().coerceAtLeast(1)
            }
        }
    }

    private fun cacheKeyForBase64(base64Str: String): String {
        val len = base64Str.length
        val head = if (len > 48) base64Str.substring(0, 48) else base64Str
        val tail = if (len > 48) base64Str.substring(len - 32) else ""
        return "$len:${head.hashCode()}:${tail.hashCode()}"
    }

    fun getCachedImageBitmap(base64Str: String): ImageBitmap? {
        if (base64Str.isBlank() || base64Str.startsWith("PRESET_") || base64Str.startsWith("SAMPLE_")) {
            return null
        }
        return imageBitmapCache.get(cacheKeyForBase64(base64Str))
    }

    suspend fun decodeBase64ToImageBitmapCached(base64Str: String): ImageBitmap? {
        if (base64Str.isBlank() || base64Str.startsWith("PRESET_") || base64Str.startsWith("SAMPLE_")) {
            return null
        }
        val key = cacheKeyForBase64(base64Str)
        imageBitmapCache.get(key)?.let { return it }
        return withContext(Dispatchers.Default) {
            imageBitmapCache.get(key)?.let { return@withContext it }
            val decoded = decodeBase64ToBitmap(base64Str)?.asImageBitmap()
            if (decoded != null) {
                imageBitmapCache.put(key, decoded)
            }
            decoded
        }
    }

    fun decodeBase64ToBitmap(base64Str: String): Bitmap? {
        if (base64Str.isBlank() || base64Str.startsWith("PRESET_") || base64Str.startsWith("SAMPLE_")) {
            return null
        }
        return try {
            val clean = base64Str.substringAfter("base64,", base64Str)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
