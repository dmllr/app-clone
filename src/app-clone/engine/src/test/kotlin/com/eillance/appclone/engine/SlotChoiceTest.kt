package com.eillance.appclone.engine

import com.eillance.appclone.engine.host.Slot
import com.eillance.appclone.engine.host.leastNeeded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlotChoiceTest {
    private val now = 1_000_000L
    private val foreground = 100
    private val cached = 400

    private fun slot(number: Int, importance: Int?, usedAgo: Long = 60_000, isOwned: Boolean = true) =
        Slot(number, isOwned, importance, usedAt = if (isOwned) now - usedAgo else 0)

    @Test
    fun `a slot without an owner comes first, then one whose process is gone`() {
        val gone = slot(1, importance = null)
        val free = slot(2, importance = null, isOwned = false)
        assertEquals(free, listOf(slot(0, cached), gone, free).leastNeeded(now))
        assertEquals(gone, listOf(slot(0, cached), gone).leastNeeded(now))
    }

    @Test
    fun `the least important process makes room, and among equals the oldest`() {
        val oldest = slot(2, cached, usedAgo = 90_000)
        assertEquals(oldest, listOf(slot(0, foreground, usedAgo = 99_000), slot(1, cached), oldest).leastNeeded(now))
    }

    @Test
    fun `a profile that is just starting keeps its slot although it has no process yet`() {
        val starting = slot(0, importance = null, usedAgo = 800)
        assertTrue(starting.isBusy(now))
        assertEquals(1, listOf(starting, slot(1, cached)).leastNeeded(now).number)
    }

    @Test
    fun `a start that never happened does not block its slot`() {
        assertFalse(slot(0, importance = null, usedAgo = 30_000).isBusy(now))
        assertFalse("The clock was set back", slot(0, importance = null, usedAgo = -30_000).isBusy(now))
    }
}
