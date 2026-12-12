package com.lumina.downloader.engine

import com.lumina.downloader.data.SegmentState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentPoolTest {

    @Test
    fun `claimOrSteal splits large range at 4k aligned midpoint`() {
        val total = 16L * 1024L * 1024L // 16 MiB
        val pool = SegmentPool.fresh(total)

        val slot0 = pool.claimOrSteal()
        assertNotNull(slot0)
        assertEquals(0L, slot0!!.start)
        assertEquals(total, slot0.end.get())

        val slot1 = pool.claimOrSteal()
        assertNotNull(slot1)
        assertEquals(8L * 1024L * 1024L, slot1!!.start)
        assertEquals(total, slot1.end.get())
        assertEquals(8L * 1024L * 1024L, slot0.end.get())
        assertEquals(0L, slot1.start % 4096L)
    }

    @Test
    fun `claimOrSteal refuses to split below 2x min split size`() {
        val small = SegmentPool.MIN_SPLIT_BYTES + 4096L
        val pool = SegmentPool.fresh(small)

        val slot0 = pool.claimOrSteal()
        assertNotNull(slot0)
        val slot1 = pool.claimOrSteal()
        assertNull(slot1)
    }

    @Test
    fun `resume restores partial segments and tracks completion`() {
        val saved = listOf(
            SegmentState(id = 0, start = 0L, pos = 4096L, end = 4096L),
            SegmentState(id = 1, start = 4096L, pos = 6000L, end = 8192L)
        )
        val pool = SegmentPool(saved)
        assertFalse(pool.allDone())
        assertEquals(6000L, pool.totalDownloaded())

        val slot = pool.claimOrSteal()
        assertNotNull(slot)
        assertEquals(1, slot!!.id)
        slot.pos.set(8192L)

        assertTrue(pool.allDone())
        assertEquals(8192L, pool.totalDownloaded())
    }
}
