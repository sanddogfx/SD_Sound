package com.sanddogfx.sdsound.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListeningHistoryTest {
    private var clock = 1_000L
    private fun history(kv: KeyValueStore = InMemoryKeyValueStore()) = ListeningHistory(kv) { clock++ }

    @Test fun recentIsNewestFirst() {
        val h = history()
        h.record("a", "A", 10_000, 600_000)
        h.started("http://pod/1", "Ep 1", "Pod")
        h.record("b", "B", 20_000, 600_000)
        assertEquals(listOf("b", "http://pod/1", "a"), h.recent().map { it.uri })
        assertEquals(2, h.recent(2).size)
        assertTrue(h["http://pod/1"]!!.isPodcast)
        assertEquals("Pod", h["http://pod/1"]!!.subtitle)
    }

    @Test fun remainingAndProgress() {
        val h = history()
        h.record("a", "A", 150_000, 600_000)
        val e = h["a"]!!
        assertEquals(450_000, e.remainingMs)
        assertEquals(0.25f, e.progress)
        assertEquals(ListenState.STARTED, e.state)
        h.record("b", "B", 5_000, 0)
        assertNull(h["b"]!!.remainingMs)
    }

    @Test fun lessThanAMinuteLeftIsFinished() {
        val h = history()
        h.record("a", "A", 539_000, 600_000)
        assertFalse(h["a"]!!.finished)
        h.record("a", "A", 545_000, 600_000)
        assertTrue(h["a"]!!.finished)
        assertEquals(ListenState.FINISHED, h["a"]!!.state)
        // Listening again does not drop the mark by itself.
        h.record("a", "A", 30_000, 600_000)
        assertTrue(h["a"]!!.finished)
    }

    @Test fun durationIsKeptWhenUnknownLater() {
        val h = history()
        h.record("a", "A", 10_000, 600_000)
        h.record("a", "A", 20_000, 0)
        assertEquals(600_000, h["a"]!!.durationMs)
    }

    @Test fun manualMarkAndEnded() {
        val h = history()
        h.setFinished("a", "A", true)
        assertTrue(h["a"]!!.finished)
        h.setFinished("a", "A", false)
        assertEquals(ListenState.NEW, h["a"]!!.state)
        h.record("b", "B", 100_000, 600_000)
        h.ended("b", "B")
        assertTrue(h["b"]!!.finished)
        assertEquals(1f, h["b"]!!.progress)
    }

    @Test fun removeAndPersist() {
        val kv = InMemoryKeyValueStore()
        val h = history(kv)
        h.record("a", "A", 10_000, 600_000)
        h.record("b", "B", 10_000, 600_000)
        h.remove("a")
        val again = history(kv)
        assertEquals(listOf("b"), again.recent().map { it.uri })
    }

    @Test fun keepsOnlyTheNewest() {
        val h = history()
        repeat(ListeningHistory.MAX_ENTRIES + 5) { h.record("f$it", "F$it", 10_000, 600_000) }
        assertEquals(ListeningHistory.MAX_ENTRIES, h.entries.value.size)
        assertNull(h["f0"])
        assertEquals("f${ListeningHistory.MAX_ENTRIES + 4}", h.recent(1).single().uri)
    }
}
