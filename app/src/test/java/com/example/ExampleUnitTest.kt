package com.example

import com.example.data.SecurityUtils
import com.example.data.UploadProvider
import com.example.ui.LinkFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ExampleUnitTest {

    @Test
    fun testRawLinkFormatting() {
        val testUrl = "https://files.catbox.moe/abc12345.png"
        val formatted = SecurityUtils.formatLink(testUrl, markdown = false)
        assertEquals(testUrl, formatted)
    }

    @Test
    fun testMarkdownLinkFormattingUsesGenericAltText() {
        val testUrl = "https://files.catbox.moe/abc12345.png"
        val formatted = SecurityUtils.formatLink(testUrl, markdown = true)
        assertEquals("![image](https://files.catbox.moe/abc12345.png)", formatted)
        assertEquals("Raw URL", LinkFormat.RAW.label)
        assertEquals("Markdown", LinkFormat.MARKDOWN.label)
    }

    @Test
    fun testProviderTTLsAndLimits() {
        assertNull(UploadProvider.CATBOX.ttlMillis)
        assertEquals("Permanent", UploadProvider.CATBOX.durationLabel)

        assertEquals(72L * 3600L * 1000L, UploadProvider.LITTERBOX.ttlMillis)
        assertEquals("72 Hours", UploadProvider.LITTERBOX.durationLabel)

        assertEquals(3L * 3600L * 1000L, UploadProvider.UGUU.ttlMillis)
        assertEquals("3 Hours", UploadProvider.UGUU.durationLabel)

        assertEquals("200 MB", UploadProvider.CATBOX.maxFileSizeLabel)
        assertEquals("128 MB", UploadProvider.UGUU.maxFileSizeLabel)
        assertEquals("1 GB", UploadProvider.LITTERBOX.maxFileSizeLabel)
    }

    @Test
    fun testExpiryLogic() {
        val now = System.currentTimeMillis()

        // Catbox never expires
        assertFalse(UploadProvider.CATBOX.isExpired(now - 100L * 24 * 3600 * 1000L))

        // Uguu expires after 3 hours
        val twoHoursAgo = now - (2L * 3600L * 1000L)
        val fourHoursAgo = now - (4L * 3600L * 1000L)
        assertFalse(UploadProvider.UGUU.isExpired(twoHoursAgo))
        assertTrue(UploadProvider.UGUU.isExpired(fourHoursAgo))

        // Litterbox expires after 72 hours
        val fiftyHoursAgo = now - (50L * 3600L * 1000L)
        val seventyFiveHoursAgo = now - (75L * 3600L * 1000L)
        assertFalse(UploadProvider.LITTERBOX.isExpired(fiftyHoursAgo))
        assertTrue(UploadProvider.LITTERBOX.isExpired(seventyFiveHoursAgo))
    }

    @Test
    fun testFilenameSanitizationBlocksTraversalAndHeaderInjection() {
        val traversal = SecurityUtils.sanitizeFileName("../../etc/passwd.png")
        assertFalse(traversal.contains(".."))
        assertFalse(traversal.contains("/"))
        assertEquals("passwd.png", traversal)

        val crlfAttack = SecurityUtils.sanitizeFileName("photo.jpg\"\r\nX-Injected: evil")
        assertFalse(crlfAttack.contains("\r"))
        assertFalse(crlfAttack.contains("\n"))
        assertFalse(crlfAttack.contains("\""))

        val scriptExtension = SecurityUtils.sanitizeFileName("payload.php")
        assertTrue(scriptExtension.endsWith(".jpg"))
    }

    @Test
    fun testStrictHttpsUrlValidation() {
        // Legitimate HTTPS links
        assertTrue(SecurityUtils.isValidHttpsUrl("https://files.catbox.moe/abc123.jpg"))
        assertTrue(SecurityUtils.isValidHttpsUrl("https://litter.catbox.moe/xyz789.png"))
        assertTrue(SecurityUtils.isValidHttpsUrl("https://a.uguu.se/test123.webp"))

        // Rejected unsafe or malformed links
        assertFalse(SecurityUtils.isValidHttpsUrl("http://files.catbox.moe/abc123.jpg"))
        assertFalse(SecurityUtils.isValidHttpsUrl("javascript:alert(1)"))
        assertFalse(SecurityUtils.isValidHttpsUrl("file:///etc/passwd"))
        assertFalse(SecurityUtils.isValidHttpsUrl("https://127.0.0.1/secret.png"))
        assertFalse(SecurityUtils.isValidHttpsUrl("https://169.254.169.254/latest/meta-data/"))
        assertFalse(SecurityUtils.isValidHttpsUrl("https://localhost/admin"))
        assertFalse(SecurityUtils.isValidHttpsUrl("https://files.catbox.moe/a b.jpg"))
        assertFalse(SecurityUtils.isValidHttpsUrl(""))
    }

    @Test
    fun testMimeTypeAllowlist() {
        assertTrue(SecurityUtils.isAllowedImageMimeType("image/jpeg"))
        assertTrue(SecurityUtils.isAllowedImageMimeType("image/png"))
        assertTrue(SecurityUtils.isAllowedImageMimeType("image/webp"))
        assertFalse(SecurityUtils.isAllowedImageMimeType("image/svg+xml"))
        assertFalse(SecurityUtils.isAllowedImageMimeType("text/html"))
        assertFalse(SecurityUtils.isAllowedImageMimeType("application/javascript"))
    }

    @Test
    fun testThumbnailPathConfinement() {
        val baseDir = File(System.getProperty("java.io.tmpdir"), "directdrop_test_thumbs")
        val insideFile = File(baseDir, "thumb_123.jpg")
        val escapedFile = File(baseDir, "../outside_secret.db")

        assertTrue(SecurityUtils.isPathWithinDirectory(insideFile, baseDir))
        assertFalse(SecurityUtils.isPathWithinDirectory(escapedFile, baseDir))
    }

    @Test
    fun testErrorSanitizationHidesServerInternals() {
        val rawServerLeak = IOException("PHP Fatal error in /var/www/api.php on line 84: SQLSTATE[HY000]")
        val safeMessage = SecurityUtils.sanitizeUserErrorMessage(rawServerLeak)
        assertFalse(safeMessage.contains("PHP"))
        assertFalse(safeMessage.contains("/var/www"))
        assertFalse(safeMessage.contains("SQLSTATE"))

        assertTrue(SecurityUtils.sanitizeUserErrorMessage(UnknownHostException("catbox.moe")).contains("No internet"))
        assertTrue(SecurityUtils.sanitizeUserErrorMessage(SocketTimeoutException("read timed out")).contains("timed out"))
    }

    @Test
    fun testHighVolumeHistoryProcessingLoadBenchmark() {
        val now = System.currentTimeMillis()
        val count = 10_000
        var expiredCount = 0
        val startMs = System.currentTimeMillis()
        for (i in 0 until count) {
            val provider = UploadProvider.entries[i % UploadProvider.entries.size]
            val ageMs = (i % 100) * 3600L * 1000L
            val url = "https://files.catbox.moe/item_$i.jpg"
            assertTrue(SecurityUtils.isValidHttpsUrl(url))
            if (provider.isExpired(now - ageMs)) {
                expiredCount++
            }
        }
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue("Expected some expired records in batch", expiredCount > 0)
        assertTrue("Expected 10k record checks to complete quickly, took ${elapsedMs}ms", elapsedMs < 3000)
    }
}
