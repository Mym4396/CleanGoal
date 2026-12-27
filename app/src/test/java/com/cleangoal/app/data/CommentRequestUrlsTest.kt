package com.cleangoal.app.data

import com.cleangoal.app.data.remote.CommentRequestUrls
import org.junit.Assert.assertEquals
import org.junit.Test

class CommentRequestUrlsTest {

    @Test
    fun appendsPlatformWhenMissing() {
        assertEquals(
            "https://example.invalid/v2/comment/c1?size=20&pn=1&platform=web",
            CommentRequestUrls.withWebPlatform("https://example.invalid/v2/comment/c1?size=20&pn=1"),
        )
    }

    @Test
    fun replacesExistingPlatformParamWithoutDuplicating() {
        assertEquals(
            "https://example.invalid/v2/article/1/comment?size=20&platform=web",
            CommentRequestUrls.withWebPlatform("https://example.invalid/v2/article/1/comment?size=20&platform=android&platform=ios"),
        )
    }

    @Test
    fun worksWithoutQueryAndKeepsFragment() {
        assertEquals("https://example.invalid/a?platform=web#top", CommentRequestUrls.withWebPlatform("https://example.invalid/a#top"))
    }
}
