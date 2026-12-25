package com.menash.myself.feature.learning.domain

import java.net.URI

/** A link shared into the app: the address, the YouTube video it points at, and any title the sharing app sent. */
data class SharedLink(val url: String, val videoId: String?, val title: String)

/**
 * Reads what YouTube (or anything else) shares: usually only a link, sometimes a title and then the link.
 * Pure, so it is tested without a phone.
 */
object YouTubeLink {
    private val urlPattern = Regex("""https?://\S+""")
    private val idPattern = Regex("""^[A-Za-z0-9_-]{11}$""")
    private val youTubeHosts = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be", "www.youtu.be")
    private val pathKinds = setOf("shorts", "live", "embed", "v")

    /** Null when the text holds no link at all. */
    fun parse(shared: String?): SharedLink? {
        val text = shared?.trim().orEmpty()
        val match = urlPattern.find(text) ?: return null
        val url = match.value.trimEnd('.', ',', ')', '"', '\'')
        val title = text.substring(0, match.range.first).trim().trimEnd(':', '-', '–').trim()
        return SharedLink(url, videoId(url), title)
    }

    fun videoId(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (host !in youTubeHosts) return null
        val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        val candidate = when {
            host.endsWith("youtu.be") -> segments.firstOrNull()
            segments.firstOrNull() == "watch" -> query(uri.rawQuery, "v")
            segments.size >= 2 && segments[0] in pathKinds -> segments[1]
            else -> query(uri.rawQuery, "v")
        }
        return candidate?.takeIf { idPattern.matches(it) }
    }

    /** One address per video, whatever app or tracking suffix it was shared with. */
    fun canonical(link: SharedLink): String = link.videoId?.let { "https://www.youtube.com/watch?v=$it" } ?: link.url

    private fun query(raw: String?, key: String): String? =
        raw?.split('&')?.firstNotNullOfOrNull { part ->
            val (name, value) = part.split('=', limit = 2).let { it[0] to it.getOrNull(1) }
            value.takeIf { name == key }
        }
}
