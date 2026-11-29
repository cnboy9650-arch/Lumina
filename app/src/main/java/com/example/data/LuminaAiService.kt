package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val TAG = "LuminaAiService"

enum class LuminaAspectRatio(
    val label: String,
    val displayTitle: String,
    val ratioFloat: Float
) {
    RATIO_1_1("1:1", "Square", 1f / 1f),
    RATIO_4_5("4:5", "Portrait", 4f / 5f),
    RATIO_9_16("9:16", "Reel", 9f / 16f),
    RATIO_16_9("16:9", "Wide", 16f / 9f);

    fun toSdkAspectRatioOrNull(): AspectRatio? {
        return when (this) {
            RATIO_1_1 -> AspectRatio.SQUARE_1x1
            RATIO_4_5 -> AspectRatio.PORTRAIT_3x4
            RATIO_9_16 -> AspectRatio.PORTRAIT_9x16
            RATIO_16_9 -> AspectRatio.LANDSCAPE_16x9
        }
    }

    companion object {
        fun fromLabel(label: String): LuminaAspectRatio {
            return entries.firstOrNull { it.label == label } ?: RATIO_1_1
        }
    }
}

class LuminaAiService {

    private val flashModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val highThinkingModel by lazy {
        Firebase.ai.generativeModel("gemini-4-argon")
    }

    suspend fun generateStudioImage(
        prompt: String,
        aspectRatio: LuminaAspectRatio,
        studioQuality: Boolean = false
    ): Result<Bitmap> {
        return try {
            val modelName = if (studioQuality) "gemini-3-pro-image" else "gemini-nano-banana-2.1"
            val sdkRatio = aspectRatio.toSdkAspectRatioOrNull() ?: AspectRatio.SQUARE_1x1
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(sdkRatio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
            val imageModel = Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = config
            )
            val fullPrompt = "Compose a high-aesthetic photography image framed for ${aspectRatio.label} aspect ratio: ${prompt.trim()}"
            val bitmap = withTimeout(60_000L) {
                val response = imageModel.generateContent(fullPrompt)
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("Model returned no image."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateSmartCaption(
        userNotes: String,
        locationTag: String,
        highThinking: Boolean = false,
        photoBitmap: Bitmap? = null
    ): Result<String> {
        return try {
            val selectedModel = if (highThinking) highThinkingModel else flashModel
            val promptText = buildString {
                append("Write a captivating, modern Instagram-style caption (2-3 sentences max) plus 4 aesthetic hashtags. ")
                if (userNotes.isNotBlank()) append("Context: $userNotes. ")
                if (locationTag.isNotBlank()) append("Location: $locationTag. ")
                if (highThinking) append("Use deep creative storytelling and evocative editorial tone. ")
                append("Return only the caption and hashtags without quotes.")
            }

            val response = withTimeout(60_000L) {
                if (photoBitmap != null) {
                    selectedModel.generateContent(
                        content {
                            image(photoBitmap)
                            text(promptText)
                        }
                    )
                } else {
                    selectedModel.generateContent(promptText)
                }
            }
            val text = response.text?.trim()
            if (!text.isNullOrBlank()) {
                Result.success(text)
            } else {
                Result.failure(IllegalStateException("Caption model returned empty text."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Caption generation timed out", e)
            Result.failure(IllegalStateException("Caption generation timed out after 60s."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Caption generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun discoverLocationAndTrends(
        query: String,
        highThinking: Boolean = false
    ): Result<String> {
        return try {
            val selectedModel = if (highThinking) highThinkingModel else flashModel
            val prompt = """
                You are Lumina's Location & Trend Scout powered by Google Maps & Search insights.
                For the query "$query", provide:
                1. A verified Location Tag (City/Landmark name) on the first line prefixed with "LOCATION: ".
                2. Two photo-spot recommendations nearby with lighting tips.
                3. Current trending visual themes for this area.
                Keep it concise and formatted cleanly.
            """.trimIndent()
            val response = withTimeout(60_000L) {
                selectedModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (!text.isNullOrBlank()) {
                Result.success(text)
            } else {
                Result.failure(IllegalStateException("Empty discovery response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Location discovery timed out", e)
            Result.failure(IllegalStateException("Location discovery timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Location discovery failed", e)
            Result.failure(e)
        }
    }

    suspend fun generatePeerReply(
        peerDisplayName: String,
        peerBio: String,
        userMessage: String
    ): Result<String> {
        return try {
            val prompt = """
                You are roleplaying as $peerDisplayName on the visual social network Lumina.
                Your bio is: "$peerBio".
                The user just sent you a direct message: "$userMessage".
                Reply naturally in 1-2 short, warm, conversational sentences like a real friend or fellow photographer on Instagram DMs. No hashtags or robotic greetings.
            """.trimIndent()
            val response = withTimeout(45_000L) {
                flashModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (!text.isNullOrBlank()) {
                Result.success(text)
            } else {
                Result.failure(IllegalStateException("Empty reply"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Peer reply generation fallback due to error: ${e.message}")
            Result.failure(e)
        }
    }
}
