package com.sanddogfx.sdsound.core

/** One step of a queue change. The player applies the same steps, so playback is not interrupted. */
sealed interface QueueOp {
    data class Remove(val index: Int) : QueueOp
    data class Insert(val index: Int, val items: List<QueueItem>) : QueueOp
    data class Move(val from: Int, val to: Int) : QueueOp
}

enum class QueueMode {
    /** Right after the file that is playing now. */
    NEXT,

    /** At the end of the queue. */
    END,
}

/**
 * The play queue: what plays now and what comes after it. Pure logic, no player involved.
 * A file is in the queue at most once: adding it again moves it instead of duplicating.
 */
object PlayQueue {

    /** Steps that put [items] into [queue] (index [current] plays now) according to [mode]. */
    fun add(queue: List<QueueItem>, current: Int, items: List<QueueItem>, mode: QueueMode): List<QueueOp> {
        val playing = queue.getOrNull(current)?.uri
        val adding = items.distinctBy { it.uri }.filter { it.uri != playing }
        if (adding.isEmpty()) return emptyList()
        val uris = adding.mapTo(HashSet()) { it.uri }
        val ops = ArrayList<QueueOp>()
        var cur = current
        var size = queue.size
        // Remove existing copies from the back, so earlier indices stay valid.
        for (i in queue.indices.reversed()) {
            if (queue[i].uri in uris) {
                ops += QueueOp.Remove(i)
                if (i < cur) cur--
                size--
            }
        }
        val at = when {
            size == 0 -> 0
            mode == QueueMode.NEXT -> (cur + 1).coerceIn(0, size)
            else -> size
        }
        ops += QueueOp.Insert(at, adding)
        return ops
    }

    /** Applies [ops] the way Media3 does, keeping track of which item plays now. */
    fun apply(session: LastSession, ops: List<QueueOp>): LastSession {
        val list = session.items.toMutableList()
        var cur = session.index
        for (op in ops) {
            when (op) {
                is QueueOp.Remove -> {
                    if (op.index !in list.indices) continue
                    list.removeAt(op.index)
                    if (op.index < cur) cur--
                }
                is QueueOp.Insert -> {
                    val at = op.index.coerceIn(0, list.size)
                    val wasEmpty = list.isEmpty()
                    list.addAll(at, op.items)
                    if (!wasEmpty && at <= cur) cur += op.items.size
                }
                is QueueOp.Move -> {
                    if (op.from !in list.indices || op.to !in list.indices) continue
                    list.add(op.to, list.removeAt(op.from))
                    cur = movedIndex(cur, op.from, op.to)
                }
            }
        }
        return LastSession(list, cur.coerceIn(0, (list.size - 1).coerceAtLeast(0)))
    }

    /** Where the item at [index] ends up after the item at [from] moves to [to]. */
    fun movedIndex(index: Int, from: Int, to: Int): Int = when {
        index == from -> to
        from < index && to >= index -> index - 1
        from > index && to <= index -> index + 1
        else -> index
    }
}
