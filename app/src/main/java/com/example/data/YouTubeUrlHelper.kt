package com.example.data

import android.net.Uri

data class ValidatedYouTubeMedia(
    val embedUrl: String,
    val openInYouTubeUrl: String,
    val videoId: String? = null,
    val playlistId: String? = null,
    val playlistIndexOneBased: Int? = null
) {
    val thumbnailUrl: String?
        get() = videoId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" }
}

object YouTubeUrlHelper {

    const val APP_EMBED_ORIGIN = "https://com.aistudio.sciencelift.kxpvqr"

    private val ALLOWED_HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "youtu.be",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com"
    )

    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    private val PLAYLIST_ID_REGEX = Regex("^[A-Za-z0-9_-]{10,64}$")

    fun isAllowedYouTubeHost(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase() != "https") return false
        val host = uri.host?.lowercase() ?: return false
        return host in ALLOWED_HOSTS
    }

    /**
     * Strictly validates a YouTube video or playlist URL and produces canonical HTTPS
     * embed and external-launch URLs built exclusively from regex-validated IDs.
     * Returns null for non-HTTPS, non-YouTube, or malformed URLs.
     */
    fun parseAndValidate(rawUrl: String?): ValidatedYouTubeMedia? {
        if (rawUrl.isNullOrBlank()) return null
        val trimmed = rawUrl.trim()
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() != "https") return null
        val host = uri.host?.lowercase() ?: return null
        if (host !in ALLOWED_HOSTS) return null

        val pathSegments = uri.pathSegments.orEmpty()
        val rawList = uri.getQueryParameter("list")?.takeIf { PLAYLIST_ID_REGEX.matches(it) }
        val rawIndex = uri.getQueryParameter("index")?.toIntOrNull()?.coerceIn(1, 200)

        var rawVideo: String? = uri.getQueryParameter("v")?.takeIf { VIDEO_ID_REGEX.matches(it) }
        if (rawVideo == null) {
            rawVideo = when {
                host == "youtu.be" && pathSegments.isNotEmpty() ->
                    pathSegments.firstOrNull()?.takeIf { VIDEO_ID_REGEX.matches(it) }
                pathSegments.size >= 2 && (pathSegments[0] == "embed" || pathSegments[0] == "shorts" || pathSegments[0] == "live") ->
                    pathSegments[1].takeIf { VIDEO_ID_REGEX.matches(it) }
                else -> null
            }
        }

        val encodedOrigin = Uri.encode(APP_EMBED_ORIGIN)

        if (rawVideo != null) {
            val embed = buildString {
                append("https://www.youtube.com/embed/")
                append(rawVideo)
                append("?rel=0&modestbranding=1&playsinline=1&enablejsapi=1&origin=")
                append(encodedOrigin)
            }
            val watch = buildString {
                append("https://www.youtube.com/watch?v=")
                append(rawVideo)
                if (rawList != null) {
                    append("&list=")
                    append(rawList)
                }
            }
            return ValidatedYouTubeMedia(
                embedUrl = embed,
                openInYouTubeUrl = watch,
                videoId = rawVideo,
                playlistId = rawList,
                playlistIndexOneBased = rawIndex
            )
        }

        if (rawList != null) {
            val zeroBasedIndex = ((rawIndex ?: 1) - 1).coerceAtLeast(0)
            val embed = "https://www.youtube.com/embed/videoseries?list=$rawList&index=$zeroBasedIndex&rel=0&modestbranding=1&playsinline=1&enablejsapi=1&origin=$encodedOrigin"
            val openUrl = if (rawIndex != null) {
                "https://www.youtube.com/watch?list=$rawList&index=$rawIndex"
            } else {
                "https://www.youtube.com/playlist?list=$rawList"
            }
            return ValidatedYouTubeMedia(
                embedUrl = embed,
                openInYouTubeUrl = openUrl,
                videoId = null,
                playlistId = rawList,
                playlistIndexOneBased = rawIndex
            )
        }

        return null
    }

    /**
     * Generates a minimal, strictly validated HTML iframe wrapper for WebView playback
     * using only the canonical embed URL produced by [parseAndValidate].
     */
    fun buildSafeEmbedHtml(media: ValidatedYouTubeMedia, autoplay: Boolean = false): String {
        val safeSrc = if (autoplay && !media.embedUrl.contains("autoplay=")) {
            "${media.embedUrl}&autoplay=1"
        } else {
            media.embedUrl
        }
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
              <style>
                * { box-sizing: border-box; }
                html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #0B0F14; overflow: hidden; }
                iframe { position: fixed; top: 0; left: 0; width: 100%; height: 100%; border: 0; display: block; }
              </style>
            </head>
            <body>
              <iframe
                src="$safeSrc"
                title="Exercise form video"
                frameborder="0"
                referrerpolicy="strict-origin-when-cross-origin"
                allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
                allowfullscreen>
              </iframe>
            </body>
            </html>
        """.trimIndent()
    }
}
