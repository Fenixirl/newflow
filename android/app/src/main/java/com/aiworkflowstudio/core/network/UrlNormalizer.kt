package com.aiworkflowstudio.core.network

/**
 * Normalizes and validates user-supplied backend server URLs so Retrofit always receives
 * a trailing slash and never assumes localhost.
 */
object UrlNormalizer {
    fun normalize(raw: String): Result<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Backend server URL is required."))
        }
        if (!trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) {
            return Result.failure(
                IllegalArgumentException("URL must begin with https:// (or http:// for debug dev).")
            )
        }
        val normalized = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        return Result.success(normalized)
    }
}
