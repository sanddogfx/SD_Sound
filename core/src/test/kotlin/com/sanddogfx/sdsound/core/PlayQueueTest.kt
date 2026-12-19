package com.sanddogfx.sdsound.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayQueueTest {
    private fun q(vararg ids: String) = ids.map { QueueItem(it, it.uppercase()) }
    private fun uris(s: LastSession) = s.items.map { it.uri }

    private fun run(queue: List<QueueItem>, current: Int, items: List<QueueItem>, mode: QueueMode): LastSession =
        PlayQueue.apply(LastSession(queue, current), PlayQueue.add(queue, current, items, mode))

    @Test fun playNextGoesAfterCurrent() {
        val s = run(q("a", "b", "c"), 1, q("x"), QueueMode.NEXT)
        assertEquals(listOf("a", "b", "x", "c"), uris(s))
        assertEquals(1, s.index)
    }

    @Test fun addToEnd() {
        val s = run(q("a", "b"), 0, q("x", "y"), QueueMode.END)
        assertEquals(listOf("a", "b", "x", "y"), uris(s))
        assertEquals(0, s.index)
    }

    @Test fun emptyQueue() {
        val s = run(emptyList(), 0, q("x"), QueueMode.NEXT)
        assertEquals(listOf("x"), uris(s))
        assertEquals(0, s.index)
    }

    @Test fun existingItemIsMovedNotDuplicated() {
        // "a" sits before the current item: it is taken out, current shifts left.
        val s = run(q("a", "b", "c", "d"), 2, q("a"), QueueMode.NEXT)
        assertEquals(listOf("b", "c", "a", "d"), uris(s))
        assertEquals("c", s.current?.uri)
        val e = run(q("a", "b", "c"), 0, q("b"), QueueMode.END)
        assertEquals(listOf("a", "c", "b"), uris(e))
    }

    @Test fun currentItemIsLeftAlone() {
        assertTrue(PlayQueue.add(q("a", "b"), 1, q("b"), QueueMode.NEXT).isEmpty())
    }

    @Test fun moveKeepsCurrent() {
        val start = LastSession(q("a", "b", "c", "d"), 1)
        val down = PlayQueue.apply(start, listOf(QueueOp.Move(0, 3)))
        assertEquals(listOf("b", "c", "d", "a"), uris(down))
        assertEquals("b", down.current?.uri)
        val self = PlayQueue.apply(start, listOf(QueueOp.Move(1, 3)))
        assertEquals(3, self.index)
        val up = PlayQueue.apply(start, listOf(QueueOp.Move(3, 0)))
        assertEquals("b", up.current?.uri)
    }

    @Test fun removeKeepsCurrent() {
        val s = PlayQueue.apply(LastSession(q("a", "b", "c"), 2), listOf(QueueOp.Remove(0)))
        assertEquals("c", s.current?.uri)
    }
}
