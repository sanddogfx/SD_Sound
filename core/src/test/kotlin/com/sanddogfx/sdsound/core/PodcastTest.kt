package com.sanddogfx.sdsound.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PodcastTest {
    @Test fun urls() {
        assertEquals(
            "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=50&country=pl&term=historia%20%C5%9Bwiata",
            PodcastApi.searchUrl(" historia świata ", "PL"),
        )
        assertEquals("https://rss.marketingtools.apple.com/api/v2/ru/podcasts/top/50/podcasts.json", PodcastApi.chartUrl("RU"))
        assertEquals("https://itunes.apple.com/by/rss/toppodcasts/limit=50/genre=1318/json", PodcastApi.chartUrl("BY", 1318))
    }

    @Test fun countries() {
        assertTrue("UA" in PodcastCountries.codes)
        assertEquals("UA", PodcastCountries.default("ua"))
        assertEquals("US", PodcastCountries.default("JP"))
        assertEquals("PL", PodcastCountries.default("pl"))
    }

    @Test fun search() {
        val r = PodcastParsers.parseSearch(
            """{"resultCount":2,"results":[
              {"collectionId":123,"collectionName":"Дело","artistName":"Автор","feedUrl":"https://x.test/rss","primaryGenreName":"History"},
              {"collectionId":5,"collectionName":"No feed"},
              {"kind":"junk"}]}""",
        )
        assertEquals(2, r.size)
        assertEquals(Podcast(123, "https://x.test/rss", "Дело", "Автор", "History"), r[0])
        assertNull(r[1].feedUrl)
        assertTrue(PodcastParsers.parseSearch("not json").isEmpty())
    }

    @Test fun chartV2() {
        val r = PodcastParsers.parseChartV2(
            """{"feed":{"results":[{"id":"1500","name":"Top One","artistName":"A","genres":[{"genreId":"1","name":"News"}]}]}}""",
        )
        assertEquals(listOf(Podcast(1500, null, "Top One", "A", "News")), r)
    }

    @Test fun chartLegacy() {
        val one = """{"feed":{"entry":{"im:name":{"label":"Solo"},"im:artist":{"label":"B"},
            "id":{"label":"u","attributes":{"im:id":"77"}},"category":{"attributes":{"label":"Technology"}}}}}"""
        assertEquals(Podcast(77, null, "Solo", "B", "Technology"), PodcastParsers.parseChartLegacy(one).single())
        val many = """{"feed":{"entry":[{"im:name":{"label":"X"},"id":{"attributes":{"im:id":"1"}}},{"im:name":{"label":"Y"},"id":{"attributes":{"im:id":"2"}}}]}}"""
        assertEquals(listOf(1L, 2L), PodcastParsers.parseChartLegacy(many).map { it.id })
    }

    private val rss = """<?xml version="1.0"?><rss xmlns:itunes="x"><channel>
        <title>Show &amp; Tell</title><itunes:author>Ann</itunes:author>
        <image><url>i</url></image>
        <item><title><![CDATA[Ep 2: "quotes"]]></title><guid isPermaLink="false">g2</guid>
          <pubDate>Mon, 02 Jan 2006 15:04:05 +0100</pubDate><itunes:duration>1:02:03</itunes:duration>
          <enclosure url="https://cdn.test/2.mp3?a=1&amp;b=2" length="1" type="audio/mpeg"/>
          <description><![CDATA[<p>Hello <b>world</b></p>]]></description></item>
        <item><title>Ep 1</title><enclosure length="1" url='http://cdn.test/1.mp3'/><itunes:duration>45</itunes:duration></item>
        <item><title>No audio</title></item>
      </channel></rss>"""

    @Test fun feed() {
        val f = PodcastParsers.parseFeed(rss)
        assertEquals("Show & Tell", f.title)
        assertEquals("Ann", f.author)
        assertEquals(2, f.episodes.size)
        val e = f.episodes[0]
        assertEquals("Ep 2: \"quotes\"", e.title)
        assertEquals("g2", e.guid)
        assertEquals("https://cdn.test/2.mp3?a=1&b=2", e.audioUrl)
        assertEquals(3_723_000, e.durationMs)
        assertEquals(1_136_210_645_000, e.publishedAt) // 2006-01-02T14:04:05Z
        assertEquals("Hello world", e.summary)
        assertEquals("http://cdn.test/1.mp3", f.episodes[1].audioUrl)
        assertEquals("http://cdn.test/1.mp3", f.episodes[1].guid)
        assertEquals(45_000, f.episodes[1].durationMs)
    }

    @Test fun dates() {
        assertEquals(0, PodcastParsers.parseRfc822("garbage"))
        assertEquals(1_136_210_645_000, PodcastParsers.parseRfc822("02 Jan 2006 14:04:05 GMT"))
        assertEquals(0, PodcastParsers.parseRfc822(null))
    }

    @Test fun store() {
        val kv = InMemoryKeyValueStore()
        val s = PodcastStore(kv)
        s.subscribe(Podcast(1, "f2", "B"), 0)
        s.subscribe(Podcast(2, "f1", "A"), 0)
        s.subscribe(Podcast(2, "f1", "A"), 0)
        s.subscribe(Podcast(3, null, "no feed"), 0)
        assertEquals(listOf("A", "B"), s.subscriptions.value.map { it.title })
        s.addPending("u", 9)
        s.finishDownload("u", "file:///x")
        val again = PodcastStore(kv)
        assertEquals("file:///x", again.localUri("u"))
        assertTrue(again.pending.value.isEmpty())
        again.unsubscribe("f1")
        assertEquals(listOf("B"), again.subscriptions.value.map { it.title })
    }
}

class PodcastUpdatesTest {
    private fun ep(id: String, t: Long) = Episode(id, id, "https://x.test/$id.mp3", publishedAt = t)

    @Test fun newerKeepsOnlyUnseenNewestFirst() {
        val eps = listOf(ep("a", 100), ep("b", 300), ep("c", 200), ep("nodate", 0))
        assertEquals(listOf("b", "c"), PodcastUpdates.newer(eps, 100).map { it.guid })
        assertTrue(PodcastUpdates.newer(eps, 300).isEmpty())
        assertEquals(300, PodcastUpdates.newest(eps))
        assertEquals(0, PodcastUpdates.newest(emptyList()))
    }

    @Test fun mergeAndCounts() {
        val p1 = Podcast(1, "f1", "One")
        val p2 = Podcast(2, "f2", "Two")
        val m = PodcastUpdates.merge(listOf(p1 to listOf(ep("a", 10), ep("b", 30)), p2 to listOf(ep("c", 20))))
        assertEquals(listOf("b", "c", "a"), m.map { it.episode.guid })
        assertEquals(mapOf("f1" to 2, "f2" to 1), PodcastUpdates.counts(m))
        assertEquals(2, PodcastUpdates.merge(listOf(p1 to listOf(ep("a", 1), ep("b", 2), ep("c", 3))), limit = 2).size)
    }

    @Test fun seenStore() {
        val kv = InMemoryKeyValueStore()
        val s = PodcastStore(kv)
        s.subscribe(Podcast(1, "f1", "One"), now = 500)
        assertEquals(500L, s.seen.value["f1"])
        s.markSeen("f1", 400)
        assertEquals(500L, s.seen.value["f1"])
        s.markSeen("f1", 900)
        assertEquals(900L, PodcastStore(kv).seen.value["f1"])
        s.unsubscribe("f1")
        assertNull(s.seen.value["f1"])
    }

    @Test fun artworkFromCatalogues() {
        val s = PodcastParsers.parseSearch(
            """{"results":[{"collectionId":1,"collectionName":"A","artworkUrl100":"https://is1.mzstatic.com/a/100x100bb.jpg","artworkUrl600":"https://is1.mzstatic.com/a/600x600bb.jpg"}]}""",
        )
        assertEquals("https://is1.mzstatic.com/a/600x600bb.jpg", s.single().artworkUrl)
        val v2 = PodcastParsers.parseChartV2("""{"feed":{"results":[{"id":"1","name":"B","artworkUrl100":"https://is1.mzstatic.com/b/100x100bb.png"}]}}""")
        assertEquals("https://is1.mzstatic.com/b/100x100bb.png", v2.single().artworkUrl)
        val legacy = PodcastParsers.parseChartLegacy(
            """{"feed":{"entry":{"im:name":{"label":"C"},"im:image":[{"label":"https://is1.mzstatic.com/c/55x55bb.png"},{"label":"https://is1.mzstatic.com/c/170x170bb.png"}],"id":{"attributes":{"im:id":"3"}}}}}""",
        )
        assertEquals("https://is1.mzstatic.com/c/170x170bb.png", legacy.single().artworkUrl)
    }

    @Test fun artworkSizes() {
        assertEquals("https://is1.mzstatic.com/x/y.jpg/300x300bb.jpg", PodcastParsers.artworkSize("https://is1.mzstatic.com/x/y.jpg/100x100bb.png", 300))
        assertEquals("https://cdn.test/cover.jpg", PodcastParsers.artworkSize("https://cdn.test/cover.jpg", 300))
    }

    @Test fun artworkFromFeed() {
        val xml = """<rss xmlns:itunes="x"><channel><title>T</title><itunes:image href="https://cdn.test/show.jpg?a=1&amp;b=2"/>
            <item><title>With</title><enclosure url="https://cdn.test/1.mp3"/><itunes:image href="https://cdn.test/ep1.jpg"/></item>
            <item><title>Without</title><enclosure url="https://cdn.test/2.mp3"/></item></channel></rss>"""
        val f = PodcastParsers.parseFeed(xml)
        assertEquals("https://cdn.test/show.jpg?a=1&b=2", f.imageUrl)
        assertEquals(listOf("https://cdn.test/ep1.jpg", ""), f.episodes.map { it.imageUrl })
        assertEquals(
            listOf("https://cdn.test/ep1.jpg", "https://cdn.test/show.jpg?a=1&b=2"),
            f.withArtwork("https://fallback.test/x.jpg").episodes.map { it.imageUrl },
        )
        // A feed without a picture falls back to the catalogue's.
        val plain = PodcastParsers.parseFeed("<rss><channel><title>T</title><item><title>E</title><enclosure url=\"https://cdn.test/1.mp3\"/></item></channel></rss>")
        assertEquals("", plain.imageUrl)
        assertEquals("https://fallback.test/x.jpg", plain.withArtwork("https://fallback.test/x.jpg").episodes.single().imageUrl)
    }

    @Test fun storeArtwork() {
        val kv = InMemoryKeyValueStore()
        val s = PodcastStore(kv)
        s.rememberArtwork("a1", "https://cdn.test/1.jpg")
        s.rememberArtwork("a2", "")
        assertEquals("https://cdn.test/1.jpg", PodcastStore(kv).artworkFor("a1"))
        assertNull(s.artworkFor("a2"))
        for (n in 1..350) s.rememberArtwork("e$n", "https://cdn.test/$n.jpg")
        assertNull(PodcastStore(kv).artworkFor("a1"))
        assertEquals("https://cdn.test/350.jpg", PodcastStore(kv).artworkFor("e350"))
        // An old subscription without a cover gets one; one that has a cover keeps it.
        s.subscribe(Podcast(1, "f1", "A"), 0)
        s.subscribe(Podcast(2, "f2", "B", artworkUrl = "https://cdn.test/b.jpg"), 0)
        s.setSubscriptionArtwork("f1", "https://cdn.test/a.jpg")
        s.setSubscriptionArtwork("f2", "https://cdn.test/other.jpg")
        assertEquals(listOf("https://cdn.test/a.jpg", "https://cdn.test/b.jpg"), PodcastStore(kv).subscriptions.value.map { it.artworkUrl })
    }
}
