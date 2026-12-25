package com.menash.myself.core.external.youtube

import com.menash.myself.feature.learning.data.VideoTitles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * YouTube's public oEmbed endpoint: the title of a video with no key and no sign-in.
 * Any failure (offline, private or removed video) is null, and the video is saved without a title.
 */
class OEmbedVideoTitles(private val timeoutMs: Int = 5_000) : VideoTitles {
    override suspend fun title(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val address = URL("$ENDPOINT?format=json&url=${URLEncoder.encode(url, "UTF-8")}")
            val connection = address.openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = timeoutMs
                connection.readTimeout = timeoutMs
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body).optString("title").trim().takeIf { it.isNotEmpty() }?.take(MAX_TITLE)
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    private companion object {
        const val ENDPOINT = "https://www.youtube.com/oembed"
        const val MAX_TITLE = 300
    }
}
