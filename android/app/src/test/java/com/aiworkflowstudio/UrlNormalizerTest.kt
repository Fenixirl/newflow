package com.aiworkflowstudio

import com.aiworkflowstudio.core.network.UrlNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlNormalizerTest {
    @Test
    fun normalizesRemoteHttpsUrlWithTrailingSlash() {
        val result = UrlNormalizer.normalize("  https://api.example.com  ")
        assertTrue(result.isSuccess)
        assertEquals("https://api.example.com/", result.getOrNull())
    }

    @Test
    fun keepsExistingTrailingSlash() {
        val result = UrlNormalizer.normalize("https://api.example.com/studio/")
        assertTrue(result.isSuccess)
        assertEquals("https://api.example.com/studio/", result.getOrNull())
    }

    @Test
    fun rejectsBlankAndMissingScheme() {
        assertTrue(UrlNormalizer.normalize("   ").isFailure)
        assertTrue(UrlNormalizer.normalize("api.example.com").isFailure)
        assertTrue(UrlNormalizer.normalize("ftp://example.com").isFailure)
    }
}
