package com.menash.myself.feature.learning.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeLinkTest {
    @Test
    fun readsEveryKindOfYouTubeAddress() {
        val id = "dQw4w9WgXcQ"
        listOf(
            "https://youtu.be/$id?si=abc123",
            "https://www.youtube.com/watch?v=$id&t=42s",
            "https://m.youtube.com/watch?feature=share&v=$id",
            "https://youtube.com/shorts/$id?si=x",
            "https://www.youtube.com/live/$id",
            "https://www.youtube.com/embed/$id",
        ).forEach { url -> assertEquals(url, id, YouTubeLink.videoId(url)) }
    }

    @Test
    fun sharedTextKeepsTheTitleBeforeTheLink() {
        val link = YouTubeLink.parse("איך לומדים מהר - https://youtu.be/dQw4w9WgXcQ?si=abc")!!
        assertEquals("איך לומדים מהר", link.title)
        assertEquals("dQw4w9WgXcQ", link.videoId)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", YouTubeLink.canonical(link))
    }

    @Test
    fun aLinkThatIsNotYouTubeIsKeptAsItIs() {
        val link = YouTubeLink.parse("https://example.com/talk.")!!
        assertNull(link.videoId)
        assertEquals("https://example.com/talk", YouTubeLink.canonical(link))
        assertEquals("", link.title)
    }

    @Test
    fun noLinkAtAll() {
        assertNull(YouTubeLink.parse("סתם טקסט"))
        assertNull(YouTubeLink.parse(null))
        assertNull(YouTubeLink.videoId("https://www.youtube.com/watch?v=short"))
        assertNull(YouTubeLink.videoId("https://evil.com/watch?v=dQw4w9WgXcQ"))
    }
}
