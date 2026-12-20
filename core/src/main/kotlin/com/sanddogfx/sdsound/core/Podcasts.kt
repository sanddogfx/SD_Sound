package com.sanddogfx.sdsound.core

import kotlinx.serialization.Serializable

/** A podcast from a catalogue (search or chart) or a subscription. [feedUrl] may be unknown for chart entries. */
@Serializable
data class Podcast(
    val id: Long? = null,
    val feedUrl: String? = null,
    val title: String,
    val author: String = "",
    val genre: String = "",
    /** Cover picture address (Apple artwork or the feed's own image); empty when unknown. */
    val artworkUrl: String = "",
)

@Serializable
data class Episode(
    /** Stable id from the feed; falls back to [audioUrl]. */
    val guid: String,
    val title: String,
    val audioUrl: String,
    val durationMs: Long = 0,
    /** Epoch millis, 0 when unknown. */
    val publishedAt: Long = 0,
    val summary: String = "",
    /** The episode's own picture, or the podcast's after [Feed.withArtwork]; empty when unknown. */
    val imageUrl: String = "",
)

data class Feed(val title: String, val author: String, val episodes: List<Episode>, val imageUrl: String = "") {
    /** Gives every episode without its own picture the podcast's ([fallback] if the feed has none). */
    fun withArtwork(fallback: String = ""): Feed {
        val art = imageUrl.ifBlank { fallback }
        return copy(episodes = episodes.map { it.copy(imageUrl = it.imageUrl.ifBlank { art }) })
    }
}

/** Apple podcast categories (genre ids). Names live in the app's string resources, keyed by [key]. */
enum class PodcastGenre(val id: Int, val key: String) {
    ARTS(1301, "arts"),
    COMEDY(1303, "comedy"),
    EDUCATION(1304, "education"),
    KIDS(1305, "kids"),
    HEALTH(1307, "health"),
    TV_FILM(1309, "tv_film"),
    MUSIC(1310, "music"),
    NEWS(1311, "news"),
    SCIENCE(1315, "science"),
    SPORTS(1316, "sports"),
    TECHNOLOGY(1318, "technology"),
    BUSINESS(1321, "business"),
    SOCIETY(1324, "society"),
    FICTION(1483, "fiction"),
    HISTORY(1487, "history"),
    TRUE_CRIME(1488, "true_crime"),
}

object PodcastCountries {
    /** Storefront codes offered for charts. Names come from the system locale. */
    val codes = listOf("RU", "PL", "BY", "UA", "US", "GB", "DE", "FR", "ES", "IT", "LT", "LV", "EE", "CZ", "KZ", "CA", "AU")

    fun default(deviceCountry: String): String {
        val cc = deviceCountry.uppercase()
        return if (cc in codes) cc else "US"
    }
}

/** Open, free sources only: Apple's public iTunes Search API and Apple's public RSS charts. No keys, no accounts. */
object PodcastApi {
    private const val ITUNES = "https://itunes.apple.com"
    private const val CHARTS = "https://rss.marketingtools.apple.com/api/v2"

    fun searchUrl(term: String, country: String, limit: Int = 50) =
        "$ITUNES/search?media=podcast&entity=podcast&limit=$limit&country=${country.lowercase()}&term=${encode(term.trim())}"

    fun lookupUrl(id: Long, country: String) =
        "$ITUNES/lookup?id=$id&entity=podcast&country=${country.lowercase()}"

    /** Top podcasts of a country; with [genreId] the per-category chart. */
    fun chartUrl(country: String, genreId: Int? = null, limit: Int = 50): String {
        val cc = country.lowercase()
        return if (genreId == null) "$CHARTS/$cc/podcasts/top/$limit/podcasts.json"
        else "$ITUNES/$cc/rss/toppodcasts/limit=$limit/genre=$genreId/json"
    }

    /** Percent-encodes [text] as UTF-8 (kept dependency-free for Kotlin Multiplatform). */
    fun encode(text: String): String {
        val sb = StringBuilder()
        for (b in text.encodeToByteArray()) {
            val c = b.toInt() and 0xFF
            val safe = c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code || c in '0'.code..'9'.code ||
                c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code
            if (safe) sb.append(c.toChar()) else {
                sb.append('%')
                sb.append("0123456789ABCDEF"[c shr 4])
                sb.append("0123456789ABCDEF"[c and 15])
            }
        }
        return sb.toString()
    }
}
