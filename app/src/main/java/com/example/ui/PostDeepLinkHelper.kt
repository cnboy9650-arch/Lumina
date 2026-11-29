package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.example.data.LuminaRepository
import com.example.data.Post

/**
 * Generates shareable deep links for Lumina posts (https://lumina.app/post/{postId} and lumina://post/{postId}),
 * parses incoming VIEW intents, and launches native Android Share Sheet intents.
 */
object PostDeepLinkHelper {
    const val DEEP_LINK_HOST = "lumina.app"
    const val APP_SCHEME = "lumina"
    const val EXTRA_DEEP_LINK_POST_ID = "extra_deep_link_post_id"

    fun buildPostDeepLink(postId: String): String = "https://$DEEP_LINK_HOST/post/$postId"

    fun buildAppPostUri(postId: String): String = "$APP_SCHEME://post/$postId"

    fun extractPostIdFromIntent(intent: Intent?): String? {
        if (intent == null) return null

        val explicitExtra = intent.getStringExtra(EXTRA_DEEP_LINK_POST_ID)?.trim()
        if (!explicitExtra.isNullOrBlank()) return explicitExtra

        val dataUri = intent.data ?: return null
        val scheme = dataUri.scheme?.lowercase().orEmpty()
        val host = dataUri.host?.lowercase().orEmpty()
        val segments = dataUri.pathSegments.orEmpty()

        return when {
            // lumina://post/{postId}
            scheme == APP_SCHEME && host == "post" -> {
                segments.firstOrNull()?.takeIf { it.isNotBlank() }
                    ?: dataUri.getQueryParameter("id")?.takeIf { it.isNotBlank() }
            }
            // https://lumina.app/post/{postId}
            (scheme == "https" || scheme == "http") && host == DEEP_LINK_HOST -> {
                if (segments.size >= 2 && segments[0].equals("post", ignoreCase = true)) {
                    segments[1].takeIf { it.isNotBlank() }
                } else {
                    dataUri.getQueryParameter("postId")?.takeIf { it.isNotBlank() }
                }
            }
            else -> null
        }
    }

    fun buildSharePayload(
        post: Post,
        authorUsername: String,
        normalizedHashtags: List<String> = LuminaRepository.parseHashtagList(post.hashtags)
    ): String {
        val safeHandle = authorUsername.ifBlank { post.authorUsername.ifBlank { "user" } }
        val deepLink = buildPostDeepLink(post.id)
        return buildString {
            append("Check out @$safeHandle's post on Lumina")
            if (post.caption.isNotBlank()) {
                append(": \"${post.caption.trim()}\"")
            }
            if (normalizedHashtags.isNotEmpty()) {
                append("\n${normalizedHashtags.joinToString(" ")}")
            }
            append("\n$deepLink")
        }
    }

    fun sharePostDeepLink(
        context: Context,
        post: Post,
        authorUsername: String,
        normalizedHashtags: List<String> = LuminaRepository.parseHashtagList(post.hashtags)
    ) {
        val safeHandle = authorUsername.ifBlank { post.authorUsername.ifBlank { "user" } }
        val shareText = buildSharePayload(post, safeHandle, normalizedHashtags)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Post by @$safeHandle on Lumina")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(sendIntent, "Share Post Link")
        context.startActivity(chooser)
    }

    fun copyPostDeepLinkToClipboard(context: Context, postId: String): String {
        val deepLink = buildPostDeepLink(postId)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Lumina Post Link", deepLink))
        return deepLink
    }
}
