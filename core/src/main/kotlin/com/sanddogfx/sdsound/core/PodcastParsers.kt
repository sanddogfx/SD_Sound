package com.sanddogfx.sdsound.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/** Parsers for the iTunes Search / Lookup API, Apple chart feeds (both formats) and podcast RSS. All tolerant: bad items are skipped. */
object PodcastParsers {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun JsonElement?.obj(): JsonObject? = this as? JsonObject
    private fun JsonElement?.arr(): JsonArray? = this as? JsonArray
    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.contentOrNull
    private fun JsonElement?.long(): Long? = (this as? JsonPrimitive)?.let { it.longOrNull ?: it.contentOrNull?.toLongOrNull() }

    private fun root(text: String): JsonObject? = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()

    /** Response of /search and /lookup. */
    fun parseSearch(text: String): List<Podcast> =
        root(text)?.get("results").arr().orEmpty().mapNotNull { e ->
            val o = e.obj() ?: return@mapNotNull null
            val title = o["collectionName"].str() ?: o["trackName"].str() ?: return@mapNotNull null
            Podcast(
                id = o["collectionId"].long() ?: o["trackId"].long(),
                feedUrl = o["feedUrl"].str()?.takeIf { it.isNotBlank() },
                title = title,
                author = o["artistName"].str().orEmpty(),
                genre = o["primaryGenreName"].str().orEmpty(),
                artworkUrl = (o["artworkUrl600"].str() ?: o["artworkUrl100"].str()).orEmpty(),
            )
        }

    /** New chart format: rss.marketingtools.apple.com/api/v2/{cc}/podcasts/top/{n}/podcasts.json. */
    fun parseChartV2(text: String): List<Podcast> =
        root(text)?.get("feed").obj()?.get("results").arr().orEmpty().mapNotNull { e ->
            val o = e.obj() ?: return@mapNotNull null
            Podcast(
                id = o["id"].long(),
                title = o["name"].str() ?: return@mapNotNull null,
                author = o["artistName"].str().orEmpty(),
                genre = o["genres"].arr()?.firstOrNull().obj()?.get("name").str().orEmpty(),
                artworkUrl = o["artworkUrl100"].str().orEmpty(),
            )
        }

    /** Old chart format used for per-category charts: itunes.apple.com/{cc}/rss/toppodcasts/.../json. */
    fun parseChartLegacy(text: String): List<Podcast> {
        val entry = root(text)?.get("feed").obj()?.get("entry")
        // A chart with a single entry comes as an object, not an array.
        val list = entry.arr() ?: listOfNotNull(entry.obj())
        return list.mapNotNull { e ->
            val o = e.obj() ?: return@mapNotNull null
            Podcast(
                id = o["id"].obj()?.get("attributes").obj()?.get("im:id").long(),
                title = o["im:name"].obj()?.get("label").str() ?: return@mapNotNull null,
                author = o["im:artist"].obj()?.get("label").str().orEmpty(),
                genre = o["category"].obj()?.get("attributes").obj()?.get("label").str().orEmpty(),
                artworkUrl = o["im:image"].arr()?.lastOrNull().obj()?.get("label").str().orEmpty(),
            )
        }
    }

    // ---- RSS ----

    fun parseFeed(xml: String, maxEpisodes: Int = 500): Feed {
        val firstItem = xml.indexOf("<item", ignoreCase = true).let { if (it < 0) xml.length else it }
        val head = xml.substring(0, firstItem)
        val title = tagText(head, "title").orEmpty()
        val author = tagText(head, "itunes:author") ?: tagText(head, "author").orEmpty()
        val episodes = ArrayList<Episode>()
        var from = firstItem
        while (true) {
            val start = xml.indexOf("<item", from, ignoreCase = true)
            if (start < 0 || episodes.size >= maxEpisodes) break
            val end = xml.indexOf("</item>", start, ignoreCase = true).let { if (it < 0) xml.length else it }
            parseItem(xml.substring(start, end))?.let(episodes::add)
            from = end + 1
        }
        return Feed(title, author, episodes, imageUrl = imageOf(head))
    }

    /** Picture of a feed head or an item: <itunes:image href="…"/>, else <image><url>…</url></image>. */
    private fun imageOf(xml: String): String {
        var from = 0
        while (true) {
            val i = xml.indexOf("<itunes:image", from, ignoreCase = true)
            if (i < 0) break
            val end = xml.indexOf('>', i).let { if (it < 0) xml.length else it }
            attr(xml.substring(i, end), "href")?.let { decodeEntities(it).trim() }?.takeIf { it.startsWith("http") }?.let { return it }
            from = end
        }
        val image = tagText(xml, "image") ?: return ""
        return tagText(image, "url")?.trim()?.takeIf { it.startsWith("http") }.orEmpty()
    }

    /**
     * Apple artwork addresses end in "/600x600bb.jpg"; the same picture exists in any size.
     * Other addresses are returned unchanged.
     */
    fun artworkSize(url: String, px: Int): String =
        if ("mzstatic.com" in url) url.replace(Regex("/\\d+x\\d+[a-z]*\\.(jpg|jpeg|png|webp)$"), "/${px}x${px}bb.jpg") else url

    private fun parseItem(item: String): Episode? {
        val audio = enclosureUrl(item) ?: return null
        val title = tagText(item, "title")?.takeIf { it.isNotBlank() } ?: return null
        val guid = tagText(item, "guid")?.takeIf { it.isNotBlank() } ?: audio
        return Episode(
            guid = guid,
            title = title,
            audioUrl = audio,
            durationMs = parseDuration(tagText(item, "itunes:duration")),
            publishedAt = parseRfc822(tagText(item, "pubDate")),
            summary = stripHtml(tagText(item, "itunes:summary") ?: tagText(item, "description").orEmpty()).take(600),
            imageUrl = itemImage(item),
        )
    }

    /** Only <itunes:image> counts for an episode: a plain <image> inside an item is not common. */
    private fun itemImage(item: String): String {
        val i = item.indexOf("<itunes:image", ignoreCase = true)
        if (i < 0) return ""
        val end = item.indexOf('>', i).let { if (it < 0) item.length else it }
        return attr(item.substring(i, end), "href")?.let { decodeEntities(it).trim() }?.takeIf { it.startsWith("http") }.orEmpty()
    }

    private fun enclosureUrl(item: String): String? {
        var from = 0
        while (true) {
            val i = item.indexOf("<enclosure", from, ignoreCase = true)
            if (i < 0) return null
            val end = item.indexOf('>', i).let { if (it < 0) item.length else it }
            val tag = item.substring(i, end)
            attr(tag, "url")?.let { return decodeEntities(it).trim().takeIf(String::isNotEmpty) }
            from = end
        }
    }

    private fun attr(tag: String, name: String): String? {
        var from = 0
        while (true) {
            val i = tag.indexOf("$name=", from, ignoreCase = true)
            if (i < 0) return null
            val prev = tag.getOrNull(i - 1)
            if (prev == null || prev.isWhitespace()) {
                val q = tag.getOrNull(i + name.length + 1) ?: return null
                if (q != '"' && q != '\'') return null
                val close = tag.indexOf(q, i + name.length + 2)
                return if (close < 0) null else tag.substring(i + name.length + 2, close)
            }
            from = i + 1
        }
    }

    /** Text of the first <[name]>…</[name]> in [xml] (CDATA and entities resolved), or null. */
    internal fun tagText(xml: String, name: String): String? {
        var from = 0
        while (true) {
            val open = xml.indexOf("<$name", from, ignoreCase = true)
            if (open < 0) return null
            val after = xml.getOrNull(open + name.length + 1)
            if (after != '>' && after != ' ' && after != '/' && after != '\n' && after != '\t' && after != '\r') {
                from = open + 1
                continue
            }
            val gt = xml.indexOf('>', open)
            if (gt < 0) return null
            if (xml[gt - 1] == '/') return ""
            val close = xml.indexOf("</$name>", gt, ignoreCase = true)
            if (close < 0) return null
            return unwrap(xml.substring(gt + 1, close)).trim()
        }
    }

    private fun unwrap(raw: String): String {
        val t = raw.trim()
        return if (t.startsWith("<![CDATA[") && t.endsWith("]]>")) t.substring(9, t.length - 3) else decodeEntities(raw)
    }

    fun decodeEntities(s: String): String {
        if ('&' !in s) return s
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '&') {
                val semi = s.indexOf(';', i)
                if (semi in i + 2..i + 10) {
                    val name = s.substring(i + 1, semi)
                    val rep = when {
                        name == "amp" -> "&"
                        name == "lt" -> "<"
                        name == "gt" -> ">"
                        name == "quot" -> "\""
                        name == "apos" -> "'"
                        name == "nbsp" -> " "
                        name.startsWith("#x") || name.startsWith("#X") -> name.substring(2).toIntOrNull(16)?.let(::codePoint)
                        name.startsWith("#") -> name.substring(1).toIntOrNull()?.let(::codePoint)
                        else -> null
                    }
                    if (rep != null) {
                        sb.append(rep)
                        i = semi + 1
                        continue
                    }
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    private fun codePoint(cp: Int): String? = when {
        cp in 0xD800..0xDFFF || cp > 0x10FFFF || cp <= 0 -> null
        cp < 0x10000 -> cp.toChar().toString()
        else -> {
            val v = cp - 0x10000
            charArrayOf((0xD800 + (v shr 10)).toChar(), (0xDC00 + (v and 0x3FF)).toChar()).concatToString()
        }
    }

    fun stripHtml(s: String): String {
        val noTags = StringBuilder()
        var inTag = false
        for (c in s) {
            when {
                c == '<' -> inTag = true
                c == '>' && inTag -> { inTag = false; noTags.append(' ') }
                !inTag -> noTags.append(c)
            }
        }
        return decodeEntities(noTags.toString()).replace(Regex("\\s+"), " ").trim()
    }

    /** "1:02:03", "45:10", "3725" or "3725.5" → millis; 0 if unknown. */
    fun parseDuration(text: String?): Long {
        val t = text?.trim().orEmpty()
        if (t.isEmpty()) return 0
        val parts = t.split(':')
        if (parts.size > 3) return 0
        var seconds = 0.0
        for (p in parts) seconds = seconds * 60 + (p.trim().toDoubleOrNull() ?: return 0)
        return (seconds * 1000).toLong().coerceAtLeast(0)
    }

    private val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    /** "Mon, 02 Jan 2006 15:04:05 +0100" → epoch millis; 0 if it cannot be read. */
    fun parseRfc822(text: String?): Long {
        val parts = text?.trim()?.replace(",", " ")?.split(Regex("\\s+"))?.filter { it.isNotEmpty() } ?: return 0
        // Optional weekday first.
        val p = if (parts.firstOrNull()?.firstOrNull()?.isLetter() == true) parts.drop(1) else parts
        if (p.size < 3) return 0
        val day = p[0].toIntOrNull() ?: return 0
        val month = months.indexOf(p[1].take(3).lowercase()) + 1
        if (month == 0) return 0
        var year = p[2].toIntOrNull() ?: return 0
        if (year < 100) year += if (year < 70) 2000 else 1900
        val time = p.getOrNull(3)?.split(':')?.map { it.toIntOrNull() ?: 0 } ?: emptyList()
        val secondsOfDay = (time.getOrElse(0) { 0 } * 3600 + time.getOrElse(1) { 0 } * 60 + time.getOrElse(2) { 0 }).toLong()
        val zone = p.getOrNull(4).orEmpty()
        val offsetMin = if (zone.length == 5 && (zone[0] == '+' || zone[0] == '-')) {
            val h = zone.substring(1, 3).toIntOrNull() ?: 0
            val m = zone.substring(3, 5).toIntOrNull() ?: 0
            (h * 60 + m) * if (zone[0] == '-') -1 else 1
        } else 0
        return ((daysFromCivil(year, month, day) * 86400L) + secondsOfDay - offsetMin * 60L) * 1000L
    }

    /** Days since 1970-01-01 (Howard Hinnant's algorithm). */
    private fun daysFromCivil(y0: Int, m: Int, d: Int): Long {
        val y = if (m <= 2) y0 - 1 else y0
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era.toLong() * 146097 + doe - 719468
    }
}
