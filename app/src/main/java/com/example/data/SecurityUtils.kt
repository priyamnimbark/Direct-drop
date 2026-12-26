package com.example.data

import java.io.File
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Security, input sanitization, URL validation, and filesystem confinement utilities.
 */
object SecurityUtils {

    private val ALLOWED_IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif"
    )

    private val BLOCKED_HOSTS = setOf(
        "localhost", "127.0.0.1", "0.0.0.0", "::1", "169.254.169.254"
    )

    /**
     * Strips path traversal segments, control characters, quotes, and special header characters
     * from a filename before sending it in a multipart upload or saving it to Room.
     */
    fun sanitizeFileName(rawName: String?, fallbackPrefix: String = "upload"): String {
        val base = rawName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.replace(Regex("[\\r\\n\\t\\u0000\"';<>|:*?]"), "")
            ?.replace("..", "")
            ?.trim()
            ?.take(120)
            .orEmpty()

        if (base.isBlank() || base == ".") {
            return "${fallbackPrefix}_${System.currentTimeMillis()}.jpg"
        }

        val dotIndex = base.lastIndexOf('.')
        return if (dotIndex > 0 && dotIndex < base.length - 1) {
            val stem = base.substring(0, dotIndex).ifBlank { fallbackPrefix }
            val ext = sanitizeImageExtension(base.substring(dotIndex + 1))
            "$stem.$ext"
        } else {
            "${base.trimEnd('.')}.jpg"
        }
    }

    /**
     * Restricts file extensions to a safe allowlist of raster image types.
     */
    fun sanitizeImageExtension(rawExtension: String?): String {
        val normalized = rawExtension
            ?.lowercase()
            ?.replace(Regex("[^a-z0-9]"), "")
            .orEmpty()
        return if (normalized in ALLOWED_IMAGE_EXTENSIONS) normalized else "jpg"
    }

    /**
     * Rejects non-image MIME types and scriptable formats such as SVG.
     */
    fun isAllowedImageMimeType(mimeType: String?): Boolean {
        if (mimeType.isNullOrBlank()) return true
        val normalized = mimeType.lowercase().substringBefore(';').trim()
        return normalized.startsWith("image/") && normalized != "image/svg+xml"
    }

    /**
     * Validates that a returned remote URL uses strict HTTPS, has a valid public host,
     * and contains no control characters or whitespace.
     */
    fun isValidHttpsUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (url.length > 2048) return false
        if (url.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }) return false

        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase() ?: return false

            if (scheme != "https") return false
            if (host.isBlank() || !host.contains('.')) return false
            if (host in BLOCKED_HOSTS) return false
            if (isPrivateOrLoopbackHost(host)) return false

            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isPrivateOrLoopbackHost(host: String): Boolean {
        return host.startsWith("127.") ||
            host.startsWith("10.") ||
            host.startsWith("192.168.") ||
            host.startsWith("169.254.") ||
            host.matches(Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*")) ||
            host.endsWith(".local") ||
            host.endsWith(".internal")
    }

    /**
     * Enforces strict directory confinement using canonical paths to prevent path traversal.
     */
    fun isPathWithinDirectory(targetFile: File, allowedDir: File): Boolean {
        return try {
            val dirCanonical = allowedDir.canonicalPath
            val targetCanonical = targetFile.canonicalPath
            targetCanonical.startsWith(dirCanonical + File.separator)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Maps technical exceptions to concise user-safe error messages without exposing
     * internal server output, stack traces, or raw HTML/PHP error responses.
     */
    fun sanitizeUserErrorMessage(error: Throwable?): String {
        return when (error) {
            is UnknownHostException -> "No internet connection. Check your network and try again."
            is SocketTimeoutException -> "The upload timed out. Try enabling compression or retry."
            is SSLException -> "Secure connection failed. Please check your device date and network."
            is IllegalArgumentException -> error.message?.take(140)
                ?: "The selected file could not be processed as an image."
            else -> {
                val msg = error?.message.orEmpty()
                when {
                    msg.contains("All upload services failed", ignoreCase = true) ->
                        "All hosting services are currently unreachable. Please try again shortly."
                    msg.contains("Unsupported file type", ignoreCase = true) ->
                        "Unsupported file type. Please choose a JPG, PNG, GIF, or WebP image."
                    msg.contains("Failed to read", ignoreCase = true) ->
                        "Could not read the selected image. Try picking it again."
                    msg.contains("exceeds", ignoreCase = true) ->
                        "Image exceeds the host file size limit. Enable compression and retry."
                    else -> "Upload failed. Check your connection or try another hosting service."
                }
            }
        }
    }

    fun formatLink(url: String, markdown: Boolean): String {
        return if (markdown) "![image]($url)" else url
    }
}
