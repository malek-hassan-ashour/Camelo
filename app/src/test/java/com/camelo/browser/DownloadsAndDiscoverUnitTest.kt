package com.camelo.browser

import com.camelo.browser.ui.browser.isFeaturedDiscoverArticle
import com.camelo.browser.ui.library.DownloadThumbnailKind
import com.camelo.browser.ui.library.classifyDownloadThumbnail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadsAndDiscoverUnitTest {

    @Test
    fun `classifyDownloadThumbnail detects images videos and pdfs accurately`() {
        assertEquals(
            DownloadThumbnailKind.IMAGE,
            classifyDownloadThumbnail("photo.jpg", "application/octet-stream"),
        )
        assertEquals(
            DownloadThumbnailKind.IMAGE,
            classifyDownloadThumbnail("asset", "image/webp"),
        )
        assertEquals(
            DownloadThumbnailKind.VIDEO,
            classifyDownloadThumbnail("clip.mp4", "application/octet-stream"),
        )
        assertEquals(
            DownloadThumbnailKind.VIDEO,
            classifyDownloadThumbnail("stream", "video/webm"),
        )
        assertEquals(
            DownloadThumbnailKind.PDF,
            classifyDownloadThumbnail("report.PDF", "application/octet-stream"),
        )
        assertEquals(
            DownloadThumbnailKind.PDF,
            classifyDownloadThumbnail("document", "application/pdf"),
        )
        assertEquals(
            DownloadThumbnailKind.NONE,
            classifyDownloadThumbnail("app-release.apk", "application/vnd.android.package-archive"),
        )
        assertEquals(
            DownloadThumbnailKind.NONE,
            classifyDownloadThumbnail("archive.zip", "application/zip"),
        )
    }

    @Test
    fun `isFeaturedDiscoverArticle mirrors Chrome Discover rhythm`() {
        assertTrue(isFeaturedDiscoverArticle(index = 0, hasImage = true))
        assertTrue(isFeaturedDiscoverArticle(index = 0, hasImage = false))
        assertFalse(isFeaturedDiscoverArticle(index = 1, hasImage = true))
        assertFalse(isFeaturedDiscoverArticle(index = 2, hasImage = true))
        assertFalse(isFeaturedDiscoverArticle(index = 3, hasImage = true))
        assertTrue(isFeaturedDiscoverArticle(index = 4, hasImage = true))
        assertFalse(isFeaturedDiscoverArticle(index = 4, hasImage = false))
        assertTrue(isFeaturedDiscoverArticle(index = 8, hasImage = true))
    }
}
