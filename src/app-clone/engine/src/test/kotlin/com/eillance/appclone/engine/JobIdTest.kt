package com.eillance.appclone.engine

import com.eillance.appclone.engine.hook.JobTranslator
import org.junit.Assert.assertEquals
import org.junit.Test

class JobIdTest {
    private val jobIds = listOf(0, 1, 11, -1, Int.MIN_VALUE, Int.MAX_VALUE)

    @Test
    fun `mapping an id twice returns it`() {
        for (profile in 1..50) for (id in jobIds) assertEquals(id, JobTranslator.mapId(profile, JobTranslator.mapId(profile, id)))
    }

    @Test
    fun `small job ids of different profiles do not collide`() {
        val mapped = (1..200).flatMap { profile -> (0..200).map { JobTranslator.mapId(profile, it) } }
        assertEquals(mapped.size, mapped.toSet().size)
    }
}
