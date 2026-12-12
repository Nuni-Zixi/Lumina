package com.lumina.downloader.engine

import com.lumina.downloader.data.SegmentState
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe, dynamic work-stealing segment pool modeled after Lumina's multi-connection engine.
 *
 * Each slot represents a half-open byte range [start, end) where [pos] is the next
 * byte to write. Idle workers claim unclaimed slots or split the largest remaining
 * slot at its 4 KiB-aligned midpoint.
 */
class SegmentPool(
    initialSegments: List<SegmentState>
) {
    class Slot(
        val id: Int,
        val start: Long,
        initialPos: Long,
        initialEnd: Long
    ) {
        val pos = AtomicLong(initialPos)
        val end = AtomicLong(initialEnd)
        val claimed = AtomicBoolean(false)

        val remaining: Long
            get() = (end.get() - pos.get()).coerceAtLeast(0L)

        val isDone: Boolean
            get() = pos.get() >= end.get()

        fun toState(): SegmentState = SegmentState(
            id = id,
            start = start,
            pos = pos.get().coerceAtMost(end.get()),
            end = end.get()
        )
    }

    private val slots = CopyOnWriteArrayList<Slot>()
    private val nextId = AtomicInteger(0)

    init {
        for (seg in initialSegments) {
            if (seg.pos < seg.end) {
                slots.add(Slot(seg.id, seg.start, seg.pos, seg.end))
                if (seg.id >= nextId.get()) {
                    nextId.set(seg.id + 1)
                }
            } else if (seg.start < seg.end) {
                // Keep completed segments for accurate progress & visual segment map
                val completed = Slot(seg.id, seg.start, seg.end, seg.end).apply {
                    claimed.set(true)
                }
                slots.add(completed)
                if (seg.id >= nextId.get()) {
                    nextId.set(seg.id + 1)
                }
            }
        }
    }

    /**
     * Returns an unclaimed slot or splits the largest remaining slot at its midpoint.
     * Returns null when no work remains or remaining chunks are below 2 * [MIN_SPLIT_BYTES].
     */
    fun claimOrSteal(): Slot? {
        // 1. Prefer any unclaimed, unfinished slot
        for (slot in slots) {
            if (!slot.isDone && slot.claimed.compareAndSet(false, true)) {
                return slot
            }
        }

        // 2. Otherwise steal from the slot with the largest remaining range (capped at MAX_SLOTS)
        if (slots.size >= MAX_SLOTS) return null
        while (true) {
            var best: Slot? = null
            var bestRemaining = 0L
            for (slot in slots) {
                val rem = slot.remaining
                if (rem > bestRemaining) {
                    bestRemaining = rem
                    best = slot
                }
            }

            if (best == null || bestRemaining < 2 * MIN_SPLIT_BYTES) {
                return null
            }

            val currentEnd = best.end.get()
            val currentPos = best.pos.get()
            val actualRemaining = currentEnd - currentPos
            if (actualRemaining < 2 * MIN_SPLIT_BYTES) {
                continue
            }

            val rawMid = currentPos + actualRemaining / 2
            val alignedMid = align4k(rawMid)
            if (alignedMid <= currentPos + MIN_SPLIT_BYTES || alignedMid >= currentEnd - MIN_SPLIT_BYTES) {
                return null
            }

            if (best.end.compareAndSet(currentEnd, alignedMid)) {
                val stolen = Slot(
                    id = nextId.getAndIncrement(),
                    start = alignedMid,
                    initialPos = alignedMid,
                    initialEnd = currentEnd
                ).apply {
                    claimed.set(true)
                }
                slots.add(stolen)
                return stolen
            }
        }
    }

    fun release(slot: Slot) {
        if (!slot.isDone) {
            slot.claimed.set(false)
        }
    }

    fun totalDownloaded(): Long = slots.sumOf { (it.pos.get() - it.start).coerceAtLeast(0L) }

    fun allDone(): Boolean = slots.isNotEmpty() && slots.all { it.isDone }

    fun snapshot(): List<SegmentState> = slots
        .map { it.toState() }
        .sortedBy { it.start }

    companion object {
        const val MIN_SPLIT_BYTES = 512L * 1024L // 512 KiB
        const val MAX_SLOTS = 32
        private const val ALIGN_MASK = 4095L

        fun align4k(value: Long): Long = (value + ALIGN_MASK) and ALIGN_MASK.inv()

        fun fresh(totalBytes: Long): SegmentPool =
            SegmentPool(listOf(SegmentState(id = 0, start = 0L, pos = 0L, end = totalBytes)))
    }
}
