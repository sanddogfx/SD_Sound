package com.sanddogfx.sdsound.podcast

import com.sanddogfx.sdsound.core.Feed
import com.sanddogfx.sdsound.core.Podcast
import com.sanddogfx.sdsound.core.PodcastApi
import com.sanddogfx.sdsound.core.PodcastParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Network side of podcasts: Apple's public search/charts and the podcasts' own RSS feeds. */
class PodcastClient {

    suspend fun search(term: String, country: String): List<Podcast> =
        PodcastParsers.parseSearch(get(PodcastApi.searchUrl(term, country)))

    suspend fun chart(country: String, genreId: Int?): List<Podcast> {
        val text = get(PodcastApi.chartUrl(country, genreId))
        return if (genreId == null) PodcastParsers.parseChartV2(text) else PodcastParsers.parseChartLegacy(text)
    }

    /** Chart entries come without a feed address; looks it up. */
    suspend fun withFeed(podcast: Podcast, country: String): Podcast {
        if (podcast.feedUrl != null) return podcast
        val id = podcast.id ?: error("no id")
        val found = PodcastParsers.parseSearch(get(PodcastApi.lookupUrl(id, country))).firstOrNull { it.feedUrl != null }
            ?: error("feed not found")
        return podcast.copy(feedUrl = found.feedUrl)
    }

    suspend fun feed(url: String): Feed = PodcastParsers.parseFeed(get(url))

    /** GET with redirects (also http to https), at most [MAX_BYTES] of text. */
    private suspend fun get(start: String): String = withContext(Dispatchers.IO) {
        var url = URL(start)
        var redirects = 0
        var result: String? = null
        while (result == null) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "SD_Sound-Android")
                setRequestProperty("Accept", "application/json, application/rss+xml, application/xml, text/xml, */*")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399 && redirects < 6) {
                    val loc = conn.getHeaderField("Location") ?: error("redirect without location")
                    url = URL(url, loc)
                    redirects++
                    continue
                }
                if (code !in 200..299) error("HTTP $code")
                val out = ByteArrayOutputStream()
                conn.inputStream.use { input ->
                    val buf = ByteArray(32 * 1024)
                    while (out.size() < MAX_BYTES) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                    }
                }
                result = out.toString(Charsets.UTF_8.name())
            } finally {
                conn.disconnect()
            }
        }
        result
    }

    private companion object {
        const val MAX_BYTES = 6 * 1024 * 1024
    }
}
